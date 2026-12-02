package mystery.game.backend.investigation.investigation.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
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

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
)
class RevealSolutionAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val clock: Clock,
    @Autowired transactions: TransactionRunner,
) {
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, investigations, allocator, clock, transactions)
    private val handler = RevealSolutionCommandHandler(investigations, recordEvents, clock, transactions)
    private val stage: StageId = StageIdMother.random()

    @Test
    fun `revealing stores the revealed solution and its event together`() = runTest {
        val investigation = ongoingInvestigation()

        handler.handle(commandFor(investigation))

        val revealed = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertEquals(setOf(stage), revealed.progress.revealedSolutions)
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(StageSolutionRevealed(stage), storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `revealing the solution again changes nothing and records no new event`() = runTest {
        val investigation = ongoingInvestigation()
        handler.handle(commandFor(investigation))
        val afterFirst = investigations.find(FindInvestigationCriteria.ById(investigation.id))

        handler.handle(commandFor(investigation))

        assertEquals(afterFirst, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `a failing recording rolls the revealed solution back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(commandFor(investigation)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress = ProgressMother.random(currentStage = stage, revealedSolutions = emptySet()),
            )
        investigations.save(investigation)
        return investigation
    }

    private fun commandFor(investigation: Investigation) =
        RevealSolutionCommand(investigation.id.value.toString(), stage.value, investigation.userId.value.toString())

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
