package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommand
import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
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
import kotlin.test.assertFailsWith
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
class FinishInvestigationAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, delayedEvents, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val handler = FinishInvestigationCommandHandler(investigations, recordEvents, clock, transactions)

    @Test
    fun `finishing stores the finished investigation and its ended event together`() = runTest {
        val investigation = ongoingInvestigation()

        handler.handle(commandFor(investigation))

        val finished = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertTrue(finished.status is InvestigationStatus.Finished)
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(InvestigationEnded, storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `a failing recording rolls the finished investigation back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(commandFor(investigation)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = startedAt)
        investigations.save(investigation)
        phones.save(PhoneMother.open(investigation.id))
        return investigation
    }

    private fun commandFor(investigation: Investigation) =
        FinishInvestigationCommand(investigation.id.value.toString(), investigation.userId.value.toString())

    private fun collidingEvent(investigationId: InvestigationId): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(1),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(10)))
}
