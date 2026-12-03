package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.PhoneContentToRecord
import mystery.game.backend.investigation.events.application.record.PhoneSenderToRecord
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordPhoneMessageReceived
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoDelayedEventRepository::class,
    MongoPhoneRepository::class,
)
class PhoneEntryConcurrencyTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )

    @Test
    fun `parallel receives of the same phone event on an opened phone store one entry and announce it once`() =
        runBlocking(Dispatchers.Default) {
            repeat(ROUNDS) {
                val investigation = ongoingInvestigation()

                coroutineScope {
                    List(PARALLEL_REQUESTS) { async { recordEvents.handle(listOf(message(investigation, "same-event")), owner(investigation)) } }
                        .awaitAll()
                }

                assertEquals(listOf("same-event"), phoneEventIds(investigation.id))
                assertEquals(listOf(1), announcedNumbers(investigation.id))
            }
        }

    @Test
    fun `parallel receives of different phone events on an opened phone number the entries without gaps or repeats`() =
        runBlocking(Dispatchers.Default) {
            repeat(ROUNDS) {
                val investigation = ongoingInvestigation()
                val ids = List(PARALLEL_REQUESTS) { "event-$it" }

                coroutineScope {
                    ids.map { id -> async { recordEvents.handle(listOf(message(investigation, id)), owner(investigation)) } }.awaitAll()
                }

                val stored = phones.find(FindPhoneCriteria.ByInvestigation(investigation.id))!!.entries
                assertEquals((1..PARALLEL_REQUESTS).toList(), stored.map { it.number.value })
                assertEquals(ids.toSet(), stored.map { it.phoneEventId.value }.toSet())
                assertEquals((1..PARALLEL_REQUESTS).toList(), announcedNumbers(investigation.id).sorted())
                val announcedByEvent =
                    storedEvents(investigation.id).map { it.payload as PhoneMessageReceived }
                        .associate { it.phoneEventId.value to it.entryNumber.value }
                assertEquals(stored.associate { it.phoneEventId.value to it.number.value }, announcedByEvent)
            }
        }

    private suspend fun ongoingInvestigation(): Investigation =
        InvestigationMother.ongoing().also {
            investigations.save(it)
            phones.save(PhoneMother.open(it.id))
        }

    private fun owner(investigation: Investigation) = investigation.userId.value.toString()

    private fun message(
        investigation: Investigation,
        phoneEventId: String,
    ) = RecordPhoneMessageReceived(
        investigation.id.value.toString(),
        phoneEventId,
        0,
        PhoneSenderToRecord.Unknown("Blocked"),
        PhoneContentToRecord.Text("Hello"),
    )

    private suspend fun phoneEventIds(investigationId: InvestigationId): List<String> =
        phones.find(FindPhoneCriteria.ByInvestigation(investigationId))?.entries.orEmpty().map { it.phoneEventId.value }

    private suspend fun announcedNumbers(investigationId: InvestigationId): List<Int> =
        storedEvents(investigationId).map { (it.payload as PhoneMessageReceived).entryNumber.value }

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
        const val ROUNDS = 10
    }
}
