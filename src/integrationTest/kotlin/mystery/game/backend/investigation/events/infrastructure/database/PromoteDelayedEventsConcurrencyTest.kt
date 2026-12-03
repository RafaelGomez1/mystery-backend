package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommand
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommand
import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
class PromoteDelayedEventsConcurrencyTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val promote = PromoteDueDelayedEventsCommandHandler(delayedEvents, events, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, delayedEvents, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val finish = FinishInvestigationCommandHandler(investigations, recordEvents, clock, transactions)

    @Test
    fun `promoting a due event records it and removes it`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val due = dueEvent(investigation)

        promote.handle(promoteCommand(investigation))

        assertEquals(listOf(announced(due, 1)), storedEvents(investigation.id).map { it.payload })
        assertEquals(listOf(due.phoneEventId()), phoneEventIds(investigation.id))
        assertEquals(emptyList(), pending(investigation.id))
    }

    @Test
    fun `parallel promotions of the same due event record it exactly once`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val due = dueEvent(investigation)

        coroutineScope {
            List(PARALLEL_REQUESTS) { async { promote.handle(promoteCommand(investigation)) } }.awaitAll()
        }

        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L), recorded.map { it.sequence.value })
        assertEquals(listOf(announced(due, 1)), recorded.map { it.payload })
        assertEquals(listOf(due.phoneEventId()), phoneEventIds(investigation.id))
        assertEquals(emptyList(), pending(investigation.id))
    }

    @Test
    fun `parallel promotions of several due events record each exactly once in order`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val due = List(3) { dueEvent(investigation, OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(30L - it)) }

        coroutineScope {
            List(PARALLEL_REQUESTS) { async { promote.handle(promoteCommand(investigation)) } }.awaitAll()
        }

        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L, 3L), recorded.map { it.sequence.value })
        assertEquals(due.mapIndexed { index, event -> announced(event, index + 1) }, recorded.map { it.payload })
        assertEquals(due.map { it.phoneEventId() }, phoneEventIds(investigation.id))
        assertEquals(emptyList(), pending(investigation.id))
    }

    @Test
    fun `promotion racing with finishing never records a phone event after the ended event`() = runBlocking(Dispatchers.Default) {
        repeat(ROUNDS) {
            val investigation = ongoingInvestigation()
            dueEvent(investigation)

            coroutineScope {
                listOf(
                    async { promote.handle(promoteCommand(investigation)) },
                    async { finish.handle(FinishInvestigationCommand(investigation.id.value.toString(), investigation.userId.value.toString())) },
                    async { promote.handle(promoteCommand(investigation)) },
                ).awaitAll()
            }

            val recorded = storedEvents(investigation.id)
            val ended = recorded.single { it.payload == InvestigationEnded }
            assertTrue(recorded.none { it.sequence.value > ended.sequence.value }, "an event follows the ended event: ${recorded.map { it.payload }}")
            assertEquals(recorded.map { it.sequence.value }, (1L..recorded.size).toList())
            assertEquals(emptyList(), pending(investigation.id))
        }
    }

    @Test
    fun `a due event of an investigation that already ended is dropped and never recorded`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        finish.handle(FinishInvestigationCommand(investigation.id.value.toString(), investigation.userId.value.toString()))
        dueEvent(investigation)

        promote.handle(promoteCommand(investigation))

        assertEquals(listOf(InvestigationEnded), storedEvents(investigation.id).map { it.payload })
        assertEquals(emptyList(), pending(investigation.id))
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        return InvestigationMother.ongoing(startedAt = startedAt, since = startedAt).also {
            investigations.save(it)
            phones.save(PhoneMother.open(it.id))
        }
    }

    private suspend fun dueEvent(
        investigation: Investigation,
        visibleAt: OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(5),
    ): DelayedEvent =
        DelayedEventMother
            .random(
                investigationId = investigation.id,
                ownerId = investigation.userId,
                payload = EventContentMother.phoneMessage(),
                visibleAt = visibleAt,
            ).also { delayedEvents.save(it) }

    private fun DelayedEvent.phoneEventId(): String = (payload as EventContent.PhoneMessage).phoneEventId.value

    private fun announced(
        event: DelayedEvent,
        number: Int,
    ) = PhoneMessageReceived(PhoneEventIdMother.of(event.phoneEventId()), PhoneEntryNumberMother.of(number))

    private suspend fun phoneEventIds(investigationId: InvestigationId): List<String> =
        phones.find(FindPhoneCriteria.ByInvestigation(investigationId))?.entries.orEmpty().map { it.phoneEventId.value }

    private fun promoteCommand(investigation: Investigation) = PromoteDueDelayedEventsCommand(investigation.id.value.toString())

    private suspend fun pending(investigationId: InvestigationId): List<DelayedEvent> =
        delayedEvents.search(
            SearchDelayedEventsCriteria.DueOf(investigationId, OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), PageSizeMother.of(50)),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
        const val ROUNDS = 15
    }
}
