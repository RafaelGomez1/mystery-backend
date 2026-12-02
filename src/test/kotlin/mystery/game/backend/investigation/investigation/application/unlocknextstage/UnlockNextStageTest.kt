package mystery.game.backend.investigation.investigation.application.unlocknextstage

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UnlockNextStageTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, repository, allocator, clock, transactions)
    private val revealHandler = RevealSolutionCommandHandler(repository, recordEvents, clock, transactions)
    private val handler = UnlockNextStageCommandHandler(repository, caseRules, recordEvents, clock, transactions)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val thirdStage = StageIdMother.of("stage-3")
    private val hintsUsed = HintCountMother.of(1)
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val startedAt = now.minusDays(1)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        caseRules.ownedBy(owner, caseId, CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage, thirdStage)))
    }

    private fun progress(
        currentStage: StageId = firstStage,
        revealedSolutions: Set<StageId> = emptySet(),
    ) = ProgressMother.random(currentStage, hintsUsed, revealedSolutions = revealedSolutions)

    private fun ongoing(progress: Progress = progress()): Investigation =
        stored(InvestigationMother.ongoing(userId = owner, caseId = caseId, startedAt = startedAt, since = startedAt, progress = progress))

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun withProgress(
        investigation: Investigation,
        progress: Progress,
    ) = Investigation.restore(
        investigation.id,
        investigation.caseId,
        investigation.userId,
        investigation.displayCode,
        investigation.startedAt,
        investigation.status,
        progress,
    )

    private fun unlockCommand(
        investigation: Investigation,
        stage: String = firstStage.value,
        userId: String = owner.value.toString(),
    ) = UnlockNextStageCommand(investigation.id.value.toString(), stage, userId)

    private fun revealCommand(
        investigation: Investigation,
        stage: StageId = firstStage,
    ) =
        RevealSolutionCommand(investigation.id.value.toString(), stage.value, owner.value.toString())

    private fun event(
        investigation: Investigation,
        sequence: SequenceNumber,
        payload: InvestigationEventPayload,
    ) = InvestigationEvent.record(investigation.id, sequence, payload, now)

    @Test
    fun `revealing the solution then unlocking moves the investigation to the next stage and keeps the revealed solution`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsUsed, emptySet(), setOf(firstStage))))
            repository.assertCount(1)
        }

    @Test
    fun `unlocking records exactly one stage unlocked event for the next stage for everyone after the solution event with consecutive sequences`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            events.assertCount(2)
            events.assertContains(event(investigation, SequenceNumber.first(), StageSolutionRevealed(firstStage)))
            val unlocked = event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage))
            events.assertContains(unlocked)
            assertEquals(Audience.Everyone, unlocked.payload.audience())
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `unlocking without revealing the solution is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<SolutionNotRevealed> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a second unlock for the same old stage is a no-op and nothing moves or is recorded again`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            handler.handle(unlockCommand(investigation))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsUsed, emptySet(), setOf(firstStage))))
            events.assertCount(2)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `unlocking the new current stage without revealing its solution is rejected and nothing moves`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            assertFailsWith<SolutionNotRevealed> { handler.handle(unlockCommand(investigation, stage = secondStage.value)) }

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsUsed, emptySet(), setOf(firstStage))))
            events.assertCount(2)
        }

    @Test
    fun `unlocking a future stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = thirdStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking an unknown stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = "unknown-stage"))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking the stale previous stage after the stage moved is a no-op and the revealed solutions stay`() =
        runTest {
            val investigation = ongoing(progress(secondStage, setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = firstStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stale stage on the last stage is a no-op without any outline error`() =
        runTest {
            val investigation = ongoing(progress(thirdStage, setOf(firstStage, secondStage, thirdStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = secondStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid stage id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidStageId> { handler.handle(unlockCommand(investigation, stage = " ")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a canceled or finished investigation rejects whatever the stage`() =
        runTest {
            val canceled =
                stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            val finished =
                stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now, now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(unlockCommand(canceled, stage = thirdStage.value)) }
            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(unlockCommand(finished, stage = "unknown-stage")) }

            repository.assertContains(canceled)
            repository.assertContains(finished)
            events.assertEmpty()
        }

    @Test
    fun `a date before the current status is rejected whatever the stage`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `unlocking on the last stage is rejected even after its solution was revealed and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(thirdStage, setOf(thirdStage)))
            clock.willReturn(now)

            assertFailsWith<NoNextStage> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking on the last stage without revealing is rejected as no next stage`() =
        runTest {
            val investigation = ongoing(progress(thirdStage))
            clock.willReturn(now)

            assertFailsWith<NoNextStage> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `walking a three stage case twice ends on the last stage with four events in order`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            revealHandler.handle(revealCommand(investigation, secondStage))
            handler.handle(unlockCommand(investigation, stage = secondStage.value))

            repository.assertContains(withProgress(investigation, Progress(thirdStage, hintsUsed, emptySet(), setOf(firstStage, secondStage))))
            events.assertCount(4)
            events.assertContains(event(investigation, SequenceNumber.first(), StageSolutionRevealed(firstStage)))
            events.assertContains(event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage)))
            events.assertContains(event(investigation, SequenceNumber.first().next().next(), StageSolutionRevealed(secondStage)))
            events.assertContains(event(investigation, SequenceNumber.first().next().next().next(), StageUnlocked(thirdStage)))
        }

    @Test
    fun `an investigation whose case is not owned is rejected and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))

            assertFailsWith<CaseNotOwned> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stale unlock is still rejected as case not owned when the case is gone and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<CaseNotOwned> { handler.handle(unlockCommand(investigation, stage = secondStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a current stage missing from the case outline is rejected and nothing changes`() =
        runTest {
            val missing = StageIdMother.of("missing-stage")
            val investigation = ongoing(progress(missing, setOf(missing)))
            clock.willReturn(now)

            assertFailsWith<StageNotFound> { handler.handle(unlockCommand(investigation, stage = StageIdMother.of("missing-stage").value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(UnlockNextStageCommand(InvestigationIdMother.random().value.toString(), firstStage.value, owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvestigationNotFound> {
                handler.handle(unlockCommand(investigation, userId = UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking before the current status date is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidInvestigationId> { handler.handle(UnlockNextStageCommand("not-a-uuid", firstStage.value, owner.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidUserId> { handler.handle(unlockCommand(investigation, userId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and no event is stored`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            events.assertEmpty()
        }
}
