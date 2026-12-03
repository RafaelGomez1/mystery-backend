package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventContent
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
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.mother.PhoneDelayMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventOutlineMother
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommand
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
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
class UnlockNextStageConcurrencyTest(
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
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, delayedEvents, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val revealSolution = RevealSolutionCommandHandler(investigations, caseRules, recordEvents, clock, transactions)
    private val unlockNextStage = UnlockNextStageCommandHandler(investigations, caseRules, recordEvents, clock, transactions)
    private val stages: List<StageId> = List(3) { StageIdMother.random() }

    @Test
    fun `parallel unlocks of the same stage all succeed and move to the next stage exactly once`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val ownerId = investigation.userId.value.toString()
        revealSolution.handle(RevealSolutionCommand(investigation.id.value.toString(), stages.first().value, ownerId))
        val command = UnlockNextStageCommand(investigation.id.value.toString(), stages.first().value, ownerId)

        coroutineScope {
            List(PARALLEL_REQUESTS) { async { unlockNextStage.handle(command) } }.awaitAll()
        }

        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertEquals(stages[1], stored.progress.currentStage)
        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L), recorded.map { it.sequence.value })
        assertEquals(listOf(StageSolutionRevealed(stages[0]), StageUnlocked(stages[1])), recorded.map { it.payload })
    }

    @Test
    fun `parallel triggers of the same stage record its immediate phone event once`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val ownerId = investigation.userId.value.toString()
        revealSolution.handle(RevealSolutionCommand(investigation.id.value.toString(), stages.first().value, ownerId))
        val command = UnlockNextStageCommand(investigation.id.value.toString(), stages.first().value, ownerId)
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.StageUnlocked(stages[1]), immediatePhoneEvents())

        coroutineScope {
            List(PARALLEL_REQUESTS) { async { unlockNextStage.handle(command) } }.awaitAll()
        }

        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L, 3L), recorded.map { it.sequence.value })
        assertEquals(1, recorded.count { it.payload is PhoneMessageReceived })
        assertTrue(recorded.last().payload is PhoneMessageReceived)
        assertEquals(1, recorded.count { it.payload == StageUnlocked(stages[1]) })
        assertEquals(emptyList(), pendingDelayedEvents(investigation.id))
    }

    @Test
    fun `parallel triggers of the same stage schedule its delayed phone event once`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val ownerId = investigation.userId.value.toString()
        revealSolution.handle(RevealSolutionCommand(investigation.id.value.toString(), stages.first().value, ownerId))
        val command = UnlockNextStageCommand(investigation.id.value.toString(), stages.first().value, ownerId)
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.StageUnlocked(stages[1]), delayedPhoneEvents())

        coroutineScope {
            List(PARALLEL_REQUESTS) { async { unlockNextStage.handle(command) } }.awaitAll()
        }

        assertEquals(listOf(1L, 2L), storedEvents(investigation.id).map { it.sequence.value })
        assertTrue(pendingDelayedEvents(investigation.id).single().payload is EventContent.PhoneCall)
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress = ProgressMother.random(currentStage = stages[0], revealedSolutions = emptySet()),
            )
        investigations.save(investigation)
        phones.save(PhoneMother.open(investigation.id))
        caseRules.ownedBy(investigation.userId, investigation.caseId, CaseOutlineMother.ofStageIds(stages))
        return investigation
    }

    private fun immediatePhoneEvents() =
        listOf(PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(0), action = PhoneEventOutlineMother.textMessage()))

    private fun delayedPhoneEvents() =
        listOf(PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(3600), action = PhoneEventOutlineMother.call()))

    private suspend fun pendingDelayedEvents(investigationId: InvestigationId): List<DelayedEvent> =
        delayedEvents.search(
            SearchDelayedEventsCriteria.DueOf(investigationId, OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), PageSizeMother.of(10)),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
    }
}
