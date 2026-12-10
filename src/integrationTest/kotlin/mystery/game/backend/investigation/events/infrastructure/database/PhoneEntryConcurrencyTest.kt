package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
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
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.assertEquals

class PhoneEntryConcurrencyTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) : AbstractMongoAdapterTest() {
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
    fun `parallel receives of the same phone event on an opened phone store one entry and announce it once per committed call`() =
        runBlocking(Dispatchers.Default) {
            repeat(ROUNDS) {
                val investigation = ongoingInvestigation()

                coroutineScope {
                    List(PARALLEL_REQUESTS) { async { recordEvents.handle(listOf(message(investigation, "same-event")), owner(investigation)) } }
                        .awaitAll()
                }

                assertEquals(listOf("same-event"), phoneEventIds(investigation.id))
                assertEquals(List(PARALLEL_REQUESTS) { "same-event" }, announcedPhoneEventIds(investigation.id))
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
                assertEquals(ids.toSet(), announcedPhoneEventIds(investigation.id).toSet())
                assertEquals(PARALLEL_REQUESTS, announcedPhoneEventIds(investigation.id).size)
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

    private suspend fun announcedPhoneEventIds(investigationId: InvestigationId): List<String> =
        storedEvents(investigationId).map { (it.payload as PhoneMessageReceived).phoneEventId.value }

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
        const val ROUNDS = 10
    }
}
