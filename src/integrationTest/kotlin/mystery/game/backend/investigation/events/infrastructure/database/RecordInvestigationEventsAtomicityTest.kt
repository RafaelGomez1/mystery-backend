package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventCommand
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageSolutionRevealed
import mystery.game.backend.investigation.events.application.record.RecordStageUnlocked
import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.database.MongoTransactionRunner
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.data.mongodb.ReactiveMongoTransactionManager
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoInvestigationRepository::class,
)
class RecordInvestigationEventsAtomicityTest(
    @Autowired private val repository: InvestigationEventRepository,
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val jpaRepository: JpaInvestigationEventRepository,
    @Autowired private val clock: Clock,
    @Autowired private val manager: ReactiveMongoTransactionManager,
    @Autowired transactions: TransactionRunner,
) {
    private val owner = UserIdMother.random()
    private val ownerId = owner.value.toString()
    private val handler = RecordInvestigationEventsCommandHandler(repository, investigations, allocator, clock, transactions)

    @Test
    fun `a failing batch leaves no event and no gap, and the same batch can then be recorded once`() = runTest {
        val investigationId = ownedInvestigationId()
        val colliding = collidingEvent(investigationId, 2)
        repository.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(batch(investigationId, "1"), ownerId) }

        assertFalse(repository.exists(bySequence(investigationId, 1)))

        deleteStored(colliding)
        handler.handle(batch(investigationId, "1"), ownerId)

        assertEquals(listOf(1L, 2L), storedEvents(investigationId).map { it.sequence.value })
    }

    @Test
    fun `a successful batch stores consecutive events`() = runTest {
        val investigationId = ownedInvestigationId()

        handler.handle(batch(investigationId, "1"), ownerId)

        val events = storedEvents(investigationId)
        assertEquals(listOf(1L, 2L), events.map { it.sequence.value })
        assertTrue(events[0].payload is StageUnlocked)
        assertTrue(events[1].payload is StageSolutionRevealed)
    }

    @Test
    fun `two concurrent batches for the same investigation are both stored with consecutive events`() = runTest {
        val investigationId = ownedInvestigationId()
        val patientHandler =
            RecordInvestigationEventsCommandHandler(repository, investigations, allocator, clock, MongoTransactionRunner(manager, 10))
        val throwawayId = ownedInvestigationId().value.toString()
        patientHandler.handle(listOf(RecordStageUnlocked(throwawayId, "warm-up")), ownerId)

        withContext(Dispatchers.Default) {
            listOf("A", "B").map { stage -> async { patientHandler.handle(batch(investigationId, stage), ownerId) } }.awaitAll()
        }

        val events = storedEvents(investigationId)
        assertEquals(listOf(1L, 2L, 3L, 4L), events.map { it.sequence.value })
        val stages = events.map { stageOf(it) }
        assertEquals(stages[0], stages[1])
        assertEquals(stages[2], stages[3])
        assertEquals(setOf("A", "B"), stages.toSet())
    }

    private suspend fun ownedInvestigationId(): InvestigationId {
        val investigation = InvestigationMother.ongoing(userId = owner)
        investigations.save(investigation)
        return investigation.id
    }

    private fun batch(
        investigationId: InvestigationId,
        stage: String,
    ): List<RecordInvestigationEventCommand> =
        listOf(
            RecordStageUnlocked(investigationId.value.toString(), stage),
            RecordStageSolutionRevealed(investigationId.value.toString(), stage),
        )

    private fun collidingEvent(
        investigationId: InvestigationId,
        sequence: Long,
    ): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(sequence),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private suspend fun deleteStored(event: InvestigationEvent) {
        jpaRepository.deleteById(event.toDocument().id)
    }

    private fun bySequence(
        investigationId: InvestigationId,
        sequence: Long,
    ) = ExistsInvestigationEventCriteria.BySequence(investigationId, SequenceNumberMother.of(sequence))

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        repository.search(
            SearchInvestigationEventsCriteria.AfterSequence(
                investigationId,
                LastSeenSequenceMother.none(),
                PageSizeMother.of(10),
            ),
        )

    private fun stageOf(event: InvestigationEvent): String =
        when (val payload = event.payload) {
            is StageUnlocked -> payload.stage.value
            is StageSolutionRevealed -> payload.stage.value
            is HintRevealed -> payload.stage.value
            is InvestigationEnded -> error("An ended event has no stage")
        }
}
