package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Paused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationPaused
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class InvestigationTest {
    private val startedAt = OffsetDateTime.parse("2026-01-01T10:00:00Z")
    private val stateDate = OffsetDateTime.parse("2026-01-01T11:00:00Z")
    private val transitionDate = OffsetDateTime.parse("2026-01-01T12:00:00Z")
    private val stage = StageIdMother.of("stage-a")
    private val otherStage = StageIdMother.of("stage-b")
    private val progress = ProgressMother.random(currentStage = stage, hintsUsed = HintCountMother.of(2))

    private fun ongoing() = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress)

    private fun paused() = InvestigationMother.paused(startedAt = startedAt, at = stateDate, progress = progress)

    private fun canceled() = InvestigationMother.canceled(startedAt = startedAt, at = stateDate, progress = progress)

    private fun finished() = InvestigationMother.finished(startedAt = startedAt, at = stateDate, progress = progress)

    @Test
    fun `starting an investigation is ongoing since the start date at the first stage with no hints`() {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()

        val investigation = Investigation.start(id, caseId, userId, displayCode, startedAt)

        assertEquals(id, investigation.id)
        assertEquals(caseId, investigation.caseId)
        assertEquals(userId, investigation.userId)
        assertEquals(displayCode, investigation.displayCode)
        assertEquals(startedAt, investigation.startedAt)
        assertEquals(Ongoing(startedAt), investigation.status)
        assertEquals(Progress(StageId.first(), HintCountMother.of(0)), investigation.progress)
    }

    @Test
    fun `starting with a non UTC date normalizes startedAt, and the status to UTC`() {
        val local = OffsetDateTime.parse("2026-01-01T12:00:00+02:00")
        val utc = OffsetDateTime.parse("2026-01-01T10:00:00Z")

        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), local)

        assertEquals(ZoneOffset.UTC, investigation.startedAt.offset)
        assertEquals(utc, investigation.startedAt)
        assertEquals(Ongoing(utc), investigation.status)
    }

    @Test
    fun `restoring normalizes startedAt to UTC`() {
        val investigation =
            Investigation.restore(
                InvestigationIdMother.random(),
                CaseIdMother.random(),
                UserIdMother.random(),
                DisplayCodeMother.random(),
                OffsetDateTime.parse("2026-01-01T12:00:00+02:00"),
                Ongoing(startedAt),
                progress,
            )

        assertEquals(startedAt, investigation.startedAt)
        assertEquals(ZoneOffset.UTC, investigation.startedAt.offset)
    }

    @Test
    fun `pausing an ongoing investigation returns a paused one at that date and leaves the original ongoing`() {
        val investigation = ongoing()

        val paused = investigation.pause(transitionDate)

        assertEquals(Paused(transitionDate), paused.status)
        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `resuming an ongoing investigation is a no-op that keeps the original date`() {
        val investigation = ongoing()

        val resumed = investigation.resume(transitionDate)

        assertEquals(investigation, resumed)
        assertSame(investigation, resumed)
        assertEquals(Ongoing(stateDate), resumed.status)
    }

    @Test
    fun `canceling an ongoing investigation returns a canceled one and leaves the original ongoing`() {
        val investigation = ongoing()

        val canceled = investigation.cancel(transitionDate)

        assertEquals(Canceled(transitionDate), canceled.status)
        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `finishing an ongoing investigation returns a finished one and leaves the original ongoing`() {
        val investigation = ongoing()

        val finished = investigation.finish(transitionDate)

        assertEquals(Finished(transitionDate), finished.status)
        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `pausing a paused investigation is a no-op that keeps the original date`() {
        val investigation = paused()

        val pausedAgain = investigation.pause(transitionDate)

        assertEquals(investigation, pausedAgain)
        assertSame(investigation, pausedAgain)
        assertEquals(Paused(stateDate), pausedAgain.status)
    }

    @Test
    fun `resuming a paused investigation returns an ongoing one since that date and leaves the original paused`() {
        val investigation = paused()

        val resumed = investigation.resume(transitionDate)

        assertEquals(Ongoing(transitionDate), resumed.status)
        assertEquals(Paused(stateDate), investigation.status)
    }

    @Test
    fun `canceling a paused investigation returns a canceled one and leaves the original paused`() {
        val investigation = paused()

        val canceled = investigation.cancel(transitionDate)

        assertEquals(Canceled(transitionDate), canceled.status)
        assertEquals(Paused(stateDate), investigation.status)
    }

    @Test
    fun `finishing a paused investigation is rejected as paused and changes nothing`() {
        val investigation = paused()

        assertFailsWith<InvestigationPaused> { investigation.finish(transitionDate) }

        assertEquals(Paused(stateDate), investigation.status)
    }

    @Test
    fun `pausing a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.pause(transitionDate) }

        assertEquals(Canceled(stateDate), investigation.status)
    }

    @Test
    fun `resuming a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.resume(transitionDate) }

        assertEquals(Canceled(stateDate), investigation.status)
    }

    @Test
    fun `canceling a canceled investigation is a no-op that keeps the original date`() {
        val investigation = canceled()

        val canceledAgain = investigation.cancel(transitionDate)

        assertEquals(investigation, canceledAgain)
        assertSame(investigation, canceledAgain)
        assertEquals(Canceled(stateDate), canceledAgain.status)
    }

    @Test
    fun `finishing a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.finish(transitionDate) }

        assertEquals(Canceled(stateDate), investigation.status)
    }

    @Test
    fun `pausing a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.pause(transitionDate) }

        assertEquals(Finished(stateDate), investigation.status)
    }

    @Test
    fun `resuming a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.resume(transitionDate) }

        assertEquals(Finished(stateDate), investigation.status)
    }

    @Test
    fun `canceling a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.cancel(transitionDate) }

        assertEquals(Finished(stateDate), investigation.status)
    }

    @Test
    fun `finishing a finished investigation is a no-op that keeps the original date`() {
        val investigation = finished()

        val finishedAgain = investigation.finish(transitionDate)

        assertEquals(investigation, finishedAgain)
        assertSame(investigation, finishedAgain)
        assertEquals(Finished(stateDate), finishedAgain.status)
    }

    @Test
    fun `startedAt is unchanged after pause, resume and finish`() {
        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), startedAt)

        val paused = investigation.pause(stateDate)
        assertEquals(startedAt, paused.startedAt)
        val resumed = paused.resume(transitionDate)
        assertEquals(startedAt, resumed.startedAt)
        val finished = resumed.finish(transitionDate.plusHours(1))
        assertEquals(startedAt, finished.startedAt)
    }

    @Test
    fun `transition dates are normalized to UTC`() {
        val investigation = ongoing()
        val local = OffsetDateTime.parse("2026-01-01T14:00:00+02:00")

        val paused = investigation.pause(local)

        val status = paused.status
        assertTrue(status is Paused)
        assertEquals(ZoneOffset.UTC, status.at.offset)
        assertEquals(transitionDate, status.at)
    }

    @Test
    fun `a transition date equal to the current state date is accepted`() {
        val investigation = ongoing()

        val paused = investigation.pause(stateDate)

        assertEquals(Paused(stateDate), paused.status)
    }

    @Test
    fun `a transition date before the current state date fails and changes nothing`() {
        val beforeState = stateDate.minusSeconds(1)

        val ongoingForPause = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForPause.pause(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForPause.status)

        val ongoingForCancel = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForCancel.cancel(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForCancel.status)

        val ongoingForFinish = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForFinish.finish(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForFinish.status)

        val pausedForResume = paused()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { pausedForResume.resume(beforeState) }
        assertEquals(Paused(stateDate), pausedForResume.status)

        val pausedForCancel = paused()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { pausedForCancel.cancel(beforeState) }
        assertEquals(Paused(stateDate), pausedForCancel.status)

        val ongoingForAdvance = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForAdvance.advanceTo(otherStage, beforeState) }
        assertEquals(progress, ongoingForAdvance.progress)

        val ongoingForHint = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForHint.useHint(beforeState) }
        assertEquals(progress, ongoingForHint.progress)
    }

    @Test
    fun `advancing an ongoing investigation moves the stage, keeps the hint count and leaves the original untouched`() {
        val investigation = ongoing()

        val advanced = investigation.advanceTo(otherStage, transitionDate)

        assertEquals(Progress(otherStage, progress.hintsUsed), advanced.progress)
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `advancing to the current stage is a no-op`() {
        val investigation = ongoing()

        val advanced = investigation.advanceTo(stage, transitionDate)

        assertEquals(investigation, advanced)
        assertSame(investigation, advanced)
    }

    @Test
    fun `advancing keeps the ongoing status date`() {
        val investigation = ongoing()

        val advanced = investigation.advanceTo(otherStage, transitionDate)

        assertEquals(Ongoing(stateDate), advanced.status)
    }

    @Test
    fun `advancing a paused investigation is rejected as paused`() {
        val investigation = paused()

        assertFailsWith<InvestigationPaused> { investigation.advanceTo(otherStage, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `advancing a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.advanceTo(otherStage, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `advancing a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.advanceTo(otherStage, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `advancing to the current stage of a paused investigation is still rejected`() {
        assertFailsWith<InvestigationPaused> { paused().advanceTo(stage, transitionDate) }
    }

    @Test
    fun `using a hint on an ongoing investigation adds one, keeps the stage and leaves the original untouched`() {
        val investigation = ongoing()

        val hinted = investigation.useHint(transitionDate)

        assertEquals(Progress(stage, HintCountMother.of(3)), hinted.progress)
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `using hints repeatedly counts each one`() {
        val investigation = ongoing()

        val hinted = investigation.useHint(transitionDate).useHint(transitionDate)

        assertEquals(HintCountMother.of(4), hinted.progress.hintsUsed)
    }

    @Test
    fun `using a hint on a paused investigation is rejected as paused`() {
        val investigation = paused()

        assertFailsWith<InvestigationPaused> { investigation.useHint(transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `using a hint on a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.useHint(transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `using a hint on a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.useHint(transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `a behavior never mutates its receiver`() {
        val investigation = ongoing()
        val copyBefore =
            Investigation.restore(
                investigation.id,
                investigation.caseId,
                investigation.userId,
                investigation.displayCode,
                investigation.startedAt,
                investigation.status,
                investigation.progress,
            )

        investigation.pause(transitionDate)
        investigation.cancel(transitionDate)
        investigation.finish(transitionDate)
        investigation.advanceTo(otherStage, transitionDate)
        investigation.useHint(transitionDate)

        assertEquals(copyBefore, investigation)
    }

    @Test
    fun `ongoing and paused investigations are active`() {
        assertTrue(ongoing().isActive())
        assertTrue(paused().isActive())
    }

    @Test
    fun `canceled and finished investigations are not active`() {
        assertFalse(canceled().isActive())
        assertFalse(finished().isActive())
    }
}
