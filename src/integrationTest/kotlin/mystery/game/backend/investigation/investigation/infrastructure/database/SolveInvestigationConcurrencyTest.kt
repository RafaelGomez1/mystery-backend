package mystery.game.backend.investigation.investigation.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommand
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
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
class SolveInvestigationConcurrencyTest(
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
    fun `parallel wrong accusations store exactly three failures, record three failed events, one exhausted event and one ended event and finish the investigation`() {
        runBlocking(Dispatchers.Default) {
            val investigation = investigationOnLastStage()

            val outcomes = accuseInParallel(investigation, PARALLEL_ACCUSATIONS)

            assertEquals(3, outcomes.count { it == Outcome.Accepted })
            assertEquals(PARALLEL_ACCUSATIONS - 3, outcomes.count { it == Outcome.RejectedAsFinished })
            val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
            assertEquals(FailedAccusationsMother.exhausted(), stored.progress.failedAccusations)
            assertIs<InvestigationStatus.Finished>(stored.status)
            val recorded = storedEvents(investigation.id)
            assertEquals((1L..5L).toList(), recorded.map { it.sequence.value })
            assertEquals(listOf(2, 1, 0), recorded.mapNotNull { (it.payload as? AccusationFailed)?.attemptsLeft?.value })
            assertEquals(1, recorded.count { it.payload is AccusationAttemptsExhausted })
            assertEquals(1, recorded.count { it.payload is InvestigationEnded })
            assertIs<AccusationAttemptsExhausted>(recorded[3].payload)
            assertEquals(InvestigationEnded, recorded.last().payload)
        }
    }

    private suspend fun accuseInParallel(
        investigation: Investigation,
        requests: Int,
    ): List<Outcome> =
        coroutineScope {
            List(requests) {
                async {
                    try {
                        handler.handle(commandFor(investigation))
                        Outcome.Accepted
                    } catch (_: InvestigationAlreadyFinished) {
                        Outcome.RejectedAsFinished
                    }
                }
            }.awaitAll()
        }

    private suspend fun investigationOnLastStage(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.none()),
            )
        investigations.save(investigation)
        caseRules.ownedBy(investigation.userId, investigation.caseId, CaseOutlineMother.ofStageIds(listOf(StageIdMother.random(), lastStage)))
        caseRules.withCharacters(investigation.userId, investigation.caseId, listOf(culprit, innocent).map { CharacterOutlineMother.random(id = it) })
        caseRules.withCulprit(investigation.userId, investigation.caseId, culprit)
        return investigation
    }

    private fun commandFor(investigation: Investigation) =
        SolveInvestigationCommand(investigation.id.value.toString(), innocent.value, investigation.userId.value.toString())

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private enum class Outcome { Accepted, RejectedAsFinished }

    private companion object {
        const val PARALLEL_ACCUSATIONS = 5
    }
}
