package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.shared.mother.CaseIdMother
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
    private val hint = HintIdMother.random()
    private val otherHint = HintIdMother.random()
    private val progress = ProgressMother.random(currentStage = stage, hintsUsed = HintCountMother.of(2))

    private fun ongoing() = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress)

    private fun canceled() = InvestigationMother.canceled(startedAt = startedAt, at = stateDate, progress = progress)

    private fun finished() = InvestigationMother.finished(startedAt = startedAt, at = stateDate, progress = progress)

    @Test
    fun `starting an investigation is ongoing since the start date at the first stage with no hints`() {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()
        val firstStage = StageIdMother.random()

        val investigation = Investigation.start(id, caseId, userId, displayCode, firstStage, startedAt)

        assertEquals(id, investigation.id)
        assertEquals(caseId, investigation.caseId)
        assertEquals(userId, investigation.userId)
        assertEquals(displayCode, investigation.displayCode)
        assertEquals(startedAt, investigation.startedAt)
        assertEquals(Ongoing(startedAt), investigation.status)
        assertEquals(Progress(firstStage, HintCountMother.of(0)), investigation.progress)
    }

    @Test
    fun `starting with a non UTC date normalizes startedAt, and the status to UTC`() {
        val local = OffsetDateTime.parse("2026-01-01T12:00:00+02:00")
        val utc = OffsetDateTime.parse("2026-01-01T10:00:00Z")

        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), StageIdMother.random(), local)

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
    fun `finishing an ongoing investigation returns a finished one and leaves the original ongoing`() {
        val investigation = ongoing()

        val finished = investigation.finish(transitionDate)

        assertEquals(Finished(transitionDate), finished.status)
        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `finishing a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.finish(transitionDate) }

        assertEquals(Canceled(stateDate), investigation.status)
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
    fun `startedAt is unchanged after finish`() {
        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), StageIdMother.random(), startedAt)

        assertEquals(startedAt, investigation.finish(transitionDate).startedAt)
    }

    @Test
    fun `transition dates are normalized to UTC`() {
        val investigation = ongoing()
        val local = OffsetDateTime.parse("2026-01-01T14:00:00+02:00")

        val finished = investigation.finish(local)

        val status = finished.status
        assertTrue(status is Finished)
        assertEquals(ZoneOffset.UTC, status.at.offset)
        assertEquals(transitionDate, status.at)
    }

    @Test
    fun `a transition date equal to the current state date is accepted`() {
        val investigation = ongoing()

        val finished = investigation.finish(stateDate)

        assertEquals(Finished(stateDate), finished.status)
    }

    @Test
    fun `a transition date before the current state date fails and changes nothing`() {
        val beforeState = stateDate.minusSeconds(1)

        val ongoingForFinish = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForFinish.finish(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForFinish.status)

        val ongoingForHint = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForHint.revealHint(stage, hint, beforeState) }
        assertEquals(progress, ongoingForHint.progress)
    }

    @Test
    fun `revealing a hint adds it to the revealed set, counts it, keeps the stage and leaves the original untouched`() {
        val investigation = ongoing()

        val revealed = investigation.revealHint(stage, hint, transitionDate)

        assertEquals(Progress(stage, HintCountMother.of(3), setOf(RevealedHint(stage, hint))), revealed.progress)
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `revealing different hints counts each one`() {
        val investigation = ongoing()

        val revealed = investigation.revealHint(stage, hint, transitionDate).revealHint(stage, otherHint, transitionDate)

        assertEquals(HintCountMother.of(4), revealed.progress.hintsUsed)
        assertEquals(setOf(RevealedHint(stage, hint), RevealedHint(stage, otherHint)), revealed.progress.revealedHints)
    }

    @Test
    fun `revealing the same hint again returns the same instance`() {
        val once = ongoing().revealHint(stage, hint, transitionDate)

        val twice = once.revealHint(stage, hint, transitionDate)

        assertSame(once, twice)
        assertEquals(HintCountMother.of(3), twice.progress.hintsUsed)
    }

    @Test
    fun `revealing a hint of a stage that is not the current one is rejected`() {
        val investigation = ongoing()

        assertFailsWith<StageNotCurrent> { investigation.revealHint(otherStage, hint, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `revealing a hint on a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.revealHint(stage, hint, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `revealing a hint on a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.revealHint(stage, hint, transitionDate) }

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

        investigation.finish(transitionDate)
        investigation.revealHint(stage, hint, transitionDate)

        assertEquals(copyBefore, investigation)
    }

    @Test
    fun `an ongoing investigation is active`() {
        assertTrue(ongoing().isActive())
    }

    @Test
    fun `canceled and finished investigations are not active`() {
        assertFalse(canceled().isActive())
        assertFalse(finished().isActive())
    }
}
