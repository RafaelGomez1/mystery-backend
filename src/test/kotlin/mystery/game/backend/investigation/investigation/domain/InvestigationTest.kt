package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Paused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationPaused
import mystery.game.backend.investigation.investigation.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationIdMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// Pure domain test: the aggregate state machine is intricate and no handler exists yet.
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

    // ---- start ----

    @Test
    fun `starting an investigation is ongoing since the start date with the initial stage and no hints`() {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()

        val investigation = Investigation.start(id, caseId, userId, stage, startedAt)

        assertEquals(id, investigation.id)
        assertEquals(caseId, investigation.caseId)
        assertEquals(userId, investigation.userId)
        assertEquals(startedAt, investigation.startedAt)
        assertEquals(Ongoing(startedAt), investigation.status)
        assertEquals(Progress(stage, HintCountMother.of(0)), investigation.progress)
    }

    @Test
    fun `starting with a non UTC date normalizes startedAt, and the status to UTC`() {
        val local = OffsetDateTime.parse("2026-01-01T12:00:00+02:00")
        val utc = OffsetDateTime.parse("2026-01-01T10:00:00Z")
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()

        val investigation = Investigation.start(id, caseId, userId, stage, local)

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
                OffsetDateTime.parse("2026-01-01T12:00:00+02:00"),
                Ongoing(startedAt),
                progress,
            )

        assertEquals(startedAt, investigation.startedAt)
        assertEquals(ZoneOffset.UTC, investigation.startedAt.offset)
    }

    // ---- Ongoing ----

    @Test
    fun `pausing an ongoing investigation pauses it at that date`() {
        val investigation = ongoing()

        investigation.pause(transitionDate)

        assertEquals(Paused(transitionDate), investigation.status)
    }

    @Test
    fun `resuming an ongoing investigation is a no-op that keeps the original date`() {
        val investigation = ongoing()

        investigation.resume(transitionDate)

        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `canceling an ongoing investigation cancels it`() {
        val investigation = ongoing()

        investigation.cancel(transitionDate)

        assertEquals(Canceled(transitionDate), investigation.status)
    }

    @Test
    fun `finishing an ongoing investigation finishes it`() {
        val investigation = ongoing()

        investigation.finish(transitionDate)

        assertEquals(Finished(transitionDate), investigation.status)
    }

    // ---- Paused ----

    @Test
    fun `pausing a paused investigation is a no-op that keeps the original date`() {
        val investigation = paused()

        investigation.pause(transitionDate)

        assertEquals(Paused(stateDate), investigation.status)
    }

    @Test
    fun `resuming a paused investigation makes it ongoing since that date`() {
        val investigation = paused()

        investigation.resume(transitionDate)

        assertEquals(Ongoing(transitionDate), investigation.status)
    }

    @Test
    fun `canceling a paused investigation cancels it`() {
        val investigation = paused()

        investigation.cancel(transitionDate)

        assertEquals(Canceled(transitionDate), investigation.status)
    }

    @Test
    fun `finishing a paused investigation is rejected as paused and changes nothing`() {
        val investigation = paused()

        assertFailsWith<InvestigationPaused> { investigation.finish(transitionDate) }

        assertEquals(Paused(stateDate), investigation.status)
    }

    // ---- Canceled ----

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

        investigation.cancel(transitionDate)

        assertEquals(Canceled(stateDate), investigation.status)
    }

    @Test
    fun `finishing a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.finish(transitionDate) }

        assertEquals(Canceled(stateDate), investigation.status)
    }

    // ---- Finished ----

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

        investigation.finish(transitionDate)

        assertEquals(Finished(stateDate), investigation.status)
    }

    // ---- startedAt survives transitions ----

    @Test
    fun `startedAt is unchanged after pause, resume and finish`() {
        val investigation = Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), stage, startedAt)

        investigation.pause(stateDate)
        assertEquals(startedAt, investigation.startedAt)
        investigation.resume(transitionDate)
        assertEquals(startedAt, investigation.startedAt)
        investigation.finish(transitionDate.plusHours(1))
        assertEquals(startedAt, investigation.startedAt)
    }

    // ---- dates ----

    @Test
    fun `transition dates are normalized to UTC`() {
        val investigation = ongoing()
        val local = OffsetDateTime.parse("2026-01-01T14:00:00+02:00") // 12:00Z

        investigation.pause(local)

        val status = investigation.status
        assertTrue(status is Paused)
        assertEquals(ZoneOffset.UTC, status.at.offset)
        assertEquals(transitionDate, status.at)
    }

    @Test
    fun `a transition date equal to the current state date is accepted`() {
        val investigation = ongoing()

        investigation.pause(stateDate)

        assertEquals(Paused(stateDate), investigation.status)
    }

    @Test
    fun `a transition date before the current state date fails and changes nothing`() {
        val beforeState = stateDate.minusSeconds(1)

        val ongoingForPause = ongoing()
        assertFailsWith<IllegalStateException> { ongoingForPause.pause(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForPause.status)

        val ongoingForCancel = ongoing()
        assertFailsWith<IllegalStateException> { ongoingForCancel.cancel(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForCancel.status)

        val ongoingForFinish = ongoing()
        assertFailsWith<IllegalStateException> { ongoingForFinish.finish(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForFinish.status)

        val pausedForResume = paused()
        assertFailsWith<IllegalStateException> { pausedForResume.resume(beforeState) }
        assertEquals(Paused(stateDate), pausedForResume.status)

        val pausedForCancel = paused()
        assertFailsWith<IllegalStateException> { pausedForCancel.cancel(beforeState) }
        assertEquals(Paused(stateDate), pausedForCancel.status)

        val ongoingForAdvance = ongoing()
        assertFailsWith<IllegalStateException> { ongoingForAdvance.advanceTo(otherStage, beforeState) }
        assertEquals(progress, ongoingForAdvance.progress)

        val ongoingForHint = ongoing()
        assertFailsWith<IllegalStateException> { ongoingForHint.useHint(beforeState) }
        assertEquals(progress, ongoingForHint.progress)
    }

    // ---- advanceTo ----

    @Test
    fun `advancing an ongoing investigation moves the stage, keeps the hint count`() {
        val investigation = ongoing()

        investigation.advanceTo(otherStage, transitionDate)

        assertEquals(Progress(otherStage, progress.hintsUsed), investigation.progress)
    }

    @Test
    fun `advancing to the current stage is a no-op`() {
        val investigation = ongoing()

        investigation.advanceTo(stage, transitionDate)

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `advancing keeps the ongoing status date`() {
        val investigation = ongoing()

        investigation.advanceTo(otherStage, transitionDate)

        assertEquals(Ongoing(stateDate), investigation.status)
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

    // ---- useHint ----

    @Test
    fun `using a hint on an ongoing investigation adds one, keeps the stage`() {
        val investigation = ongoing()

        investigation.useHint(transitionDate)

        assertEquals(Progress(stage, HintCountMother.of(3)), investigation.progress)
    }

    @Test
    fun `using hints repeatedly counts each one`() {
        val investigation = ongoing()

        investigation.useHint(transitionDate)
        investigation.useHint(transitionDate)

        assertEquals(HintCountMother.of(4), investigation.progress.hintsUsed)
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
}
