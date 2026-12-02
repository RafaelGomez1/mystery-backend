package mystery.game.backend.investigation.investigation.application.revealsolution

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RevealSolutionTest {
    private val repository = FakeInvestigationRepository()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, repository, allocator, clock, transactions)
    private val handler = RevealSolutionCommandHandler(repository, recordEvents, clock, transactions)

    private val owner = UserIdMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val hintsUsed = HintCountMother.of(1)
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val startedAt = now.minusDays(1)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        events.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
    }

    private fun progress(
        currentStage: StageId = firstStage,
        revealedSolutions: Set<StageId> = emptySet(),
    ) = ProgressMother.random(currentStage, hintsUsed, revealedSolutions = revealedSolutions)

    private fun ongoing(progress: Progress = progress()): Investigation =
        stored(InvestigationMother.ongoing(userId = owner, startedAt = startedAt, since = startedAt, progress = progress))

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

    private fun command(
        investigation: Investigation,
        stage: String = firstStage.value,
        userId: String = owner.value.toString(),
    ) = RevealSolutionCommand(investigation.id.value.toString(), stage, userId)

    private fun revealedEvent(
        investigation: Investigation,
        sequence: SequenceNumber,
        stage: StageId,
    ) = InvestigationEvent.record(investigation.id, sequence, StageSolutionRevealed(stage), now)

    @Test
    fun `revealing the solution persists it for the current stage and keeps the stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(withProgress(investigation, Progress(firstStage, hintsUsed, emptySet(), setOf(firstStage))))
            repository.assertCount(1)
        }

    @Test
    fun `revealing the solution records exactly one solution revealed event for the display and the lead with the next sequence`() =
        runTest {
            val investigation = ongoing()
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            val expected = revealedEvent(investigation, SequenceNumber.first().next(), firstStage)
            events.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.payload.audience())
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `revealing the solution again saves and records nothing more`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first(), firstStage))
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first())
            repository.assertContains(investigation.revealSolution(firstStage, now))
        }

    @Test
    fun `revealing a solution that is already revealed leaves the investigation as it was and records nothing`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(command(investigation))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `after the stage was unlocked revealing the new stage explicitly records its own event`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            handler.handle(command(investigation))
            stored(investigation.revealSolution(firstStage, now).unlockStage(firstStage, CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage)), now))
            handler.handle(command(investigation, stage = secondStage.value))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsUsed, emptySet(), setOf(firstStage, secondStage))))
            events.assertCount(2)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first(), firstStage))
            events.assertContains(revealedEvent(investigation, SequenceNumber.first().next(), secondStage))
        }

    @Test
    fun `a stale reveal for the previous stage after the unlock saves nothing and does not reveal the new stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)
            val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage, StageIdMother.of("stage-3")))

            handler.handle(command(investigation))
            val unlocked = stored(investigation.revealSolution(firstStage, now).unlockStage(firstStage, outline, now))
            handler.handle(command(investigation, stage = firstStage.value))

            repository.assertContains(unlocked)
            events.assertCount(1)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first(), firstStage))
            assertFailsWith<SolutionNotRevealed> { unlocked.unlockStage(secondStage, outline, now) }
        }

    @Test
    fun `revealing a future stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            handler.handle(command(investigation, stage = secondStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `revealing an unknown stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            handler.handle(command(investigation, stage = StageIdMother.of("unknown-stage").value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid stage id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidStageId> { handler.handle(command(investigation, stage = " ")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a canceled investigation cannot reveal any stage`() =
        runTest {
            val investigation =
                stored(InvestigationMother.canceled(userId = owner, startedAt = startedAt, at = startedAt, progress = progress()))
            clock.willReturn(now, now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation, stage = secondStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(RevealSolutionCommand(InvestigationIdMother.random().value.toString(), firstStage.value, owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot reveal the solution and nothing changes`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvestigationNotFound> {
                handler.handle(command(investigation, userId = UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation cannot reveal the solution and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.canceled(userId = owner, startedAt = startedAt, at = startedAt, progress = progress()))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot reveal the solution and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.finished(userId = owner, startedAt = startedAt, at = startedAt, progress = progress()))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `revealing before the current status date is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidInvestigationId> { handler.handle(RevealSolutionCommand("not-a-uuid", firstStage.value, owner.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, userId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and no event is stored`() =
        runTest {
            val investigation = ongoing()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }
}
