package mystery.game.backend.investigation.investigation.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.AccusationSucceeded
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommand
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.StageIdMother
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
import kotlin.test.assertIs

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
class SolveInvestigationAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val caseRules = FakeCaseRules()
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
    private val handler = SolveInvestigationCommandHandler(investigations, caseRules, recordEvents, clock, transactions)
    private val lastStage = StageIdMother.random()
    private val culprit = CharacterIdMother.of("ada")
    private val innocent = CharacterIdMother.of("bob")

    @Test
    fun `a correct accusation stores the finished investigation with its succeeded and ended events together`() = runTest {
        val investigation = investigationOnLastStage()

        handler.handle(commandFor(investigation, culprit.value))

        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertIs<InvestigationStatus.Finished>(stored.status)
        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L), recorded.map { it.sequence.value })
        assertEquals(culprit.value, assertIs<AccusationSucceeded>(recorded.first().payload).character.value)
        assertEquals(InvestigationEnded, recorded.last().payload)
    }

    @Test
    fun `the last wrong accusation stores the finished investigation with its failed, exhausted and ended events together`() = runTest {
        val investigation = investigationOnLastStage(failedAccusations = FailedAccusationsMother.of(2))

        handler.handle(commandFor(investigation, innocent.value))

        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertIs<InvestigationStatus.Finished>(stored.status)
        assertEquals(FailedAccusationsMother.exhausted(), stored.progress.failedAccusations)
        val recorded = storedEvents(investigation.id).map { it.payload }
        assertEquals(3, recorded.size)
        assertIs<AccusationFailed>(recorded[0])
        assertIs<AccusationAttemptsExhausted>(recorded[1])
        assertEquals(InvestigationEnded, recorded[2])
    }

    @Test
    fun `a failing recording rolls the finished investigation back with it`() = runTest {
        val investigation = investigationOnLastStage()
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(commandFor(investigation, culprit.value)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    private suspend fun investigationOnLastStage(failedAccusations: FailedAccusations = FailedAccusationsMother.none()): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = failedAccusations),
            )
        investigations.save(investigation)
        caseRules.ownedBy(investigation.userId, investigation.caseId, CaseOutlineMother.ofStageIds(listOf(StageIdMother.random(), lastStage)))
        caseRules.withCharacters(investigation.userId, investigation.caseId, listOf(culprit, innocent).map { CharacterOutlineMother.random(id = it) })
        caseRules.withCulprit(investigation.userId, investigation.caseId, culprit)
        return investigation
    }

    private fun commandFor(
        investigation: Investigation,
        characterId: String,
    ) = SolveInvestigationCommand(investigation.id.value.toString(), characterId, investigation.userId.value.toString())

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
