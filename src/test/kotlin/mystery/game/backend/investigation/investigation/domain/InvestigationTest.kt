package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother

import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.mother.AccusationPhaseMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.ChallengeOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.DisclosedChallengeMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.IntroOutlineMother
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.StageHints
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.StageContentOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class InvestigationTest {
    private val startedAt = OffsetDateTime.parse("2026-01-01T10:00:00Z")
    private val stateDate = OffsetDateTime.parse("2026-01-01T11:00:00Z")
    private val transitionDate = OffsetDateTime.parse("2026-01-01T12:00:00Z")
    private val stage = StageIdMother.of("stage-a")
    private val otherStage = StageIdMother.of("stage-b")
    private val lastStage = StageIdMother.of("stage-c")
    private val outline = CaseOutlineMother.ofStageIds(listOf(stage, otherStage, lastStage))
    private val snapshot = StageHintsMother.consecutive(3)
    private val hint = snapshot.hints[0].id
    private val otherHint = snapshot.hints[1].id
    private val thirdHint = snapshot.hints[2].id
    private val progress = ProgressMother.random(currentStage = stage, stageHints = snapshot, hintsUsed = HintCountMother.of(2))

    private fun ongoing() = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress)

    private fun canceled() = InvestigationMother.canceled(startedAt = startedAt, at = stateDate, progress = progress)

    private fun finished() = InvestigationMother.finished(startedAt = startedAt, at = stateDate, progress = progress)

    @Test
    fun `starting an investigation is ongoing since the start date at the intro with no hints and none revealed`() {
        val id = InvestigationIdMother.random()
        val caseId = CaseIdMother.random()
        val userId = UserIdMother.random()
        val displayCode = DisplayCodeMother.random()
        val intro = IntroOutlineMother.random()

        val investigation = Investigation.start(id, caseId, userId, displayCode, intro, startedAt)

        assertEquals(id, investigation.id)
        assertEquals(caseId, investigation.caseId)
        assertEquals(userId, investigation.userId)
        assertEquals(displayCode, investigation.displayCode)
        assertEquals(startedAt, investigation.startedAt)
        assertEquals(Ongoing(startedAt), investigation.status)
        assertEquals(Progress(intro.id, StageHints.none(), HintCountMother.of(0), FailedAccusationsMother.none(), IntroPhase.NotStarted), investigation.progress)
    }

    @Test
    fun `starting with a non UTC date normalizes startedAt, and the status to UTC`() {
        val local = OffsetDateTime.parse("2026-01-01T12:00:00+02:00")
        val utc = OffsetDateTime.parse("2026-01-01T10:00:00Z")

        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), IntroOutlineMother.random(), local)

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
    fun `abandoning an ongoing investigation returns a canceled one and leaves the original ongoing`() {
        val investigation = ongoing()

        val abandoned = investigation.abandon(transitionDate)

        assertEquals(Canceled(transitionDate), abandoned.status)
        assertEquals(Ongoing(stateDate), investigation.status)
    }

    @Test
    fun `abandoning a canceled investigation is a no-op that keeps the original date`() {
        val investigation = canceled()

        val abandonedAgain = investigation.abandon(transitionDate)

        assertSame(investigation, abandonedAgain)
        assertEquals(Canceled(stateDate), abandonedAgain.status)
    }

    @Test
    fun `abandoning a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.abandon(transitionDate) }

        assertEquals(Finished(stateDate), investigation.status)
    }

    @Test
    fun `startedAt is unchanged after abandon`() {
        val investigation =
            Investigation.start(InvestigationIdMother.random(), CaseIdMother.random(), UserIdMother.random(), DisplayCodeMother.random(), IntroOutlineMother.random(), startedAt)

        assertEquals(startedAt, investigation.abandon(transitionDate).startedAt)
    }

    @Test
    fun `transition dates are normalized to UTC`() {
        val investigation = ongoing()
        val local = OffsetDateTime.parse("2026-01-01T14:00:00+02:00")

        val abandoned = investigation.abandon(local)

        val status = abandoned.status
        assertTrue(status is Canceled)
        assertEquals(ZoneOffset.UTC, status.at.offset)
        assertEquals(transitionDate, status.at)
    }

    @Test
    fun `a transition date equal to the current state date is accepted`() {
        val investigation = ongoing()

        val abandoned = investigation.abandon(stateDate)

        assertEquals(Canceled(stateDate), abandoned.status)
    }

    @Test
    fun `a transition date before the current state date fails and changes nothing`() {
        val beforeState = stateDate.minusSeconds(1)

        val ongoingForAbandon = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForAbandon.abandon(beforeState) }
        assertEquals(Ongoing(stateDate), ongoingForAbandon.status)

        val ongoingForHint = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForHint.revealHint(stage, hint, beforeState) }
        assertEquals(progress, ongoingForHint.progress)

        val ongoingForSolution = ongoing()
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoingForSolution.revealSolution(stage, beforeState) }
        assertEquals(progress, ongoingForSolution.progress)

        val revealed = ongoing().revealSolution(stage, transitionDate)
        assertFailsWith<TransitionDateBeforeCurrentStatus> { revealed.unlockStage(stage, outline, beforeState) }
        assertEquals(stage, revealed.progress.currentStage)
    }

    @Test
    fun `revealing a hint adds it to the revealed set, counts it, keeps the stage and leaves the original untouched`() {
        val investigation = ongoing()

        val revealed = investigation.revealHint(stage, hint, transitionDate)

        assertEquals(Progress(stage, snapshot, HintCountMother.of(3), FailedAccusationsMother.none(), IntroPhaseMother.finished(), setOf(RevealedHint(stage, hint))), revealed.progress)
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
    fun `the first hint can be revealed and the next ones in number order`() {
        val first = ongoing().revealHint(stage, hint, transitionDate)
        val second = first.revealHint(stage, otherHint, transitionDate)
        val third = second.revealHint(stage, thirdHint, transitionDate)

        assertEquals(setOf(RevealedHint(stage, hint), RevealedHint(stage, otherHint), RevealedHint(stage, thirdHint)), third.progress.revealedHints)
        assertEquals(HintCountMother.of(5), third.progress.hintsUsed)
    }

    @Test
    fun `revealing a hint before the one that precedes it is rejected`() {
        val investigation = ongoing()
        val afterFirst = investigation.revealHint(stage, hint, transitionDate)

        assertFailsWith<HintOutOfOrder> { investigation.revealHint(stage, otherHint, transitionDate) }
        assertFailsWith<HintOutOfOrder> { investigation.revealHint(stage, thirdHint, transitionDate) }
        assertFailsWith<HintOutOfOrder> { afterFirst.revealHint(stage, thirdHint, transitionDate) }
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `a hint that is not in the snapshot of the current stage is not found`() {
        val investigation = ongoing()

        assertFailsWith<HintNotFound> { investigation.revealHint(stage, HintIdMother.random(), transitionDate) }
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `the stage is checked before the hint and the hint before the revealed set`() {
        val investigation = ongoing()
        val unknown = HintIdMother.random()
        val staleRevealed = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress.copy(revealedHints = setOf(RevealedHint(stage, unknown))))

        assertFailsWith<StageNotCurrent> { investigation.revealHint(otherStage, unknown, transitionDate) }
        assertFailsWith<HintNotFound> { staleRevealed.revealHint(stage, unknown, transitionDate) }
    }

    @Test
    fun `an already revealed hint is a no-op even when the hint before it was never revealed`() {
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress.copy(revealedHints = setOf(RevealedHint(stage, thirdHint))))

        assertSame(investigation, investigation.revealHint(stage, thirdHint, transitionDate))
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
    fun `revealing the solution adds the current stage, keeps everything else and leaves the original untouched`() {
        val investigation = ongoing()

        val revealed = investigation.revealSolution(stage, transitionDate)

        assertEquals(progress.copy(revealedSolutions = setOf(stage)), revealed.progress)
        assertEquals(investigation.status, revealed.status)
        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `revealing the solution again returns the same instance`() {
        val once = ongoing().revealSolution(stage, transitionDate)

        val twice = once.revealSolution(stage, transitionDate)

        assertSame(once, twice)
    }

    @Test
    fun `revealing the solution of a stage that is not the current one returns the same instance`() {
        val investigation = ongoing()

        assertSame(investigation, investigation.revealSolution(otherStage, transitionDate))
        assertSame(investigation, investigation.revealSolution(StageIdMother.of("unknown-stage"), transitionDate))
    }

    @Test
    fun `a stale reveal of the previous stage after the unlock does not reveal the new stage`() {
        val unlocked = ongoing().revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        val stale = unlocked.revealSolution(stage, transitionDate)

        assertSame(unlocked, stale)
        assertFailsWith<SolutionNotRevealed> { stale.unlockStage(otherStage, outline, transitionDate) }
    }

    @Test
    fun `revealing the solution on a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.revealSolution(otherStage, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `revealing the solution on a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.revealSolution(otherStage, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `unlocking the next stage after the solution was revealed moves the stage and keeps the revealed solution`() {
        val revealed = ongoing().revealSolution(stage, transitionDate)

        val unlocked = revealed.unlockStage(stage, outline, transitionDate)

        assertEquals(otherStage, unlocked.progress.currentStage)
        assertEquals(setOf(stage), unlocked.progress.revealedSolutions)
        assertEquals(progress.hintsUsed, unlocked.progress.hintsUsed)
        assertEquals(stage, revealed.progress.currentStage)
    }

    @Test
    fun `unlocking replaces the hint snapshot with the hints of the next stage and keeps the revealed hints`() {
        val withHint = ongoing().revealHint(stage, hint, transitionDate)

        val unlocked = withHint.revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        assertEquals(outline.stage(otherStage)!!.hints, unlocked.progress.stageHints)
        assertEquals(snapshot, withHint.progress.stageHints)
        assertEquals(setOf(RevealedHint(stage, hint)), unlocked.progress.revealedHints)
    }

    @Test
    fun `after unlocking a hint of the previous stage is not found`() {
        val unlocked = ongoing().revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        assertFailsWith<HintNotFound> { unlocked.revealHint(otherStage, hint, transitionDate) }
    }

    @Test
    fun `unlocking the next stage without revealing the solution is rejected`() {
        val investigation = ongoing()

        assertFailsWith<SolutionNotRevealed> { investigation.unlockStage(stage, outline, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `unlocking twice for the same old stage returns the same instance the second time`() {
        val unlocked = ongoing().revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        val again = unlocked.unlockStage(stage, outline, transitionDate)

        assertSame(unlocked, again)
        assertEquals(otherStage, again.progress.currentStage)
        assertEquals(setOf(stage), again.progress.revealedSolutions)
    }

    @Test
    fun `unlocking the new current stage without revealing its solution is rejected`() {
        val unlocked = ongoing().revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        assertFailsWith<SolutionNotRevealed> { unlocked.unlockStage(otherStage, outline, transitionDate) }

        assertEquals(otherStage, unlocked.progress.currentStage)
    }

    @Test
    fun `unlocking a stage that is not the current one returns the same instance`() {
        val investigation = ongoing().revealSolution(stage, transitionDate)

        assertSame(investigation, investigation.unlockStage(lastStage, outline, transitionDate))
        assertSame(investigation, investigation.unlockStage(StageIdMother.of("unknown"), outline, transitionDate))
    }

    @Test
    fun `a non current stage is a no-op even when the current stage is missing from the case or is the last one`() {
        val missing = ongoing().revealSolution(stage, transitionDate)
        val onLast = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = ProgressMother.random(currentStage = lastStage, stageHints = outline.stage(lastStage)!!.hints, revealedSolutions = setOf(lastStage)))

        assertSame(missing, missing.unlockStage(otherStage, CaseOutlineMother.ofStageIds(listOf(otherStage, lastStage)), transitionDate))
        assertSame(onLast, onLast.unlockStage(stage, outline, transitionDate))
    }

    @Test
    fun `status and date are checked before the stage is compared`() {
        assertFailsWith<InvestigationAlreadyCanceled> { canceled().unlockStage(lastStage, outline, transitionDate) }
        assertFailsWith<InvestigationAlreadyFinished> { finished().unlockStage(lastStage, outline, transitionDate) }
        assertFailsWith<TransitionDateBeforeCurrentStatus> { ongoing().unlockStage(lastStage, outline, stateDate.minusMinutes(1)) }
    }

    @Test
    fun `unlocking the next stage on a canceled investigation is rejected as already canceled`() {
        val investigation = canceled()

        assertFailsWith<InvestigationAlreadyCanceled> { investigation.unlockStage(stage, outline, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `unlocking the next stage on a finished investigation is rejected as already finished`() {
        val investigation = finished()

        assertFailsWith<InvestigationAlreadyFinished> { investigation.unlockStage(stage, outline, transitionDate) }

        assertEquals(progress, investigation.progress)
    }

    @Test
    fun `unlocking a finished investigation on the last stage is rejected as already finished and not as the last stage`() {
        val investigation = InvestigationMother.finished(startedAt = startedAt, at = stateDate, progress = ProgressMother.random(currentStage = lastStage, stageHints = outline.stage(lastStage)!!.hints, revealedSolutions = setOf(lastStage)))

        assertFailsWith<InvestigationAlreadyFinished> { investigation.unlockStage(lastStage, outline, transitionDate) }
    }

    @Test
    fun `unlocking on the last stage is rejected even when its solution is revealed`() {
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = ProgressMother.random(currentStage = lastStage, stageHints = outline.stage(lastStage)!!.hints, revealedSolutions = setOf(lastStage)))

        assertFailsWith<NoNextStage> { investigation.unlockStage(lastStage, outline, transitionDate) }
    }

    @Test
    fun `unlocking when the current stage is not in the case is rejected`() {
        val investigation = ongoing().revealSolution(stage, transitionDate)

        assertFailsWith<StageNotFound> { investigation.unlockStage(stage, CaseOutlineMother.ofStageIds(listOf(otherStage, lastStage)), transitionDate) }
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

        investigation.abandon(transitionDate)
        investigation.revealHint(stage, hint, transitionDate)
        investigation.revealSolution(stage, transitionDate)
        investigation.revealSolution(stage, transitionDate).unlockStage(stage, outline, transitionDate)

        assertEquals(copyBefore, investigation)
    }

    @Test
    fun `disclosing a stage lists every hint of the snapshot in number order with a revealed flag derived from the revealed set`() {
        val content = StageContentOutlineMother.random(id = stage, number = StageNumberMother.of(1))
        val investigation = ongoing().revealHint(stage, hint, transitionDate)

        val disclosed = investigation.disclose(content, outline)

        assertEquals(
            snapshot.hints.map { DisclosedHint(it.number, it.id, it.text, revealed = it.id == hint) },
            disclosed.hints,
        )
    }

    @Test
    fun `disclosing a question hides its solution and walkthrough until the solution is revealed`() {
        val challenge = ChallengeOutlineMother.question()
        val content = StageContentOutlineMother.random(id = stage, number = StageNumberMother.of(1), challenge = challenge)
        val investigation = ongoing()

        val before = investigation.disclose(content, outline).challenge
        val after = investigation.revealSolution(stage, transitionDate).disclose(content, outline).challenge

        assertEquals(DisclosedChallengeMother.question(challenge.text), before)
        assertEquals(DisclosedChallengeMother.question(challenge.text, challenge.solution, challenge.walkthrough), after)
    }

    @Test
    fun `disclosing a revealed question without a walkthrough discloses none`() {
        val challenge = ChallengeOutlineMother.question(walkthrough = null)
        val content = StageContentOutlineMother.random(id = stage, number = StageNumberMother.of(1), challenge = challenge)

        val disclosed = ongoing().revealSolution(stage, transitionDate).disclose(content, outline).challenge

        assertEquals(DisclosedChallengeMother.question(challenge.text, challenge.solution, null), disclosed)
    }

    @Test
    fun `disclosing flags no hint revealed when the revealed hints belong to another stage`() {
        val content = StageContentOutlineMother.random(id = stage, number = StageNumberMother.of(1))
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = stateDate, progress = progress.copy(revealedHints = setOf(RevealedHint(otherStage, hint))))

        assertTrue(investigation.disclose(content, outline).hints.none { it.revealed })
    }

    @Test
    fun `only an ongoing investigation is ongoing`() {
        assertTrue(ongoing().isOngoing())
        assertFalse(canceled().isOngoing())
        assertFalse(finished().isOngoing())
    }

    @Test
    fun `an ongoing investigation is readable at any time`() {
        assertTrue(ongoing().isReadableAt(stateDate.plusYears(1)))
    }

    @Test
    fun `a canceled investigation is never readable`() {
        assertFalse(canceled().isReadableAt(stateDate))
        assertFalse(canceled().isReadableAt(stateDate.plusSeconds(1)))
    }

    @Test
    fun `a finished investigation is readable until fifteen minutes after it finished`() {
        val investigation = finished()

        assertTrue(investigation.isReadableAt(stateDate))
        assertTrue(investigation.isReadableAt(stateDate.plusMinutes(14).plusSeconds(59)))
        assertFalse(investigation.isReadableAt(stateDate.plusMinutes(15)))
        assertFalse(investigation.isReadableAt(stateDate.plusMinutes(15).plusSeconds(1)))
    }

    private fun onLastStage(failures: Int = 0) =
        InvestigationMother.ongoing(
            startedAt = startedAt,
            since = stateDate,
            progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.of(failures)),
        )

    private val ada = CharacterIdMother.of("ada")
    private val bob = CharacterIdMother.of("bob")
    private val carol = CharacterIdMother.of("carol")

    @Test
    fun `accusing the culprit finishes the investigation at the accusation date`() {
        val accusation = onLastStage().accuse(ada, ada, outline, transitionDate)

        assertEquals(Finished(transitionDate), assertIs<Accusation.Succeeded>(accusation).investigation.status)
    }

    @Test
    fun `the last failed attempt finishes the investigation at the accusation date`() {
        val accusation = onLastStage(failures = 2).accuse(bob, ada, outline, transitionDate)

        assertEquals(Finished(transitionDate), assertIs<Accusation.Exhausted>(accusation).investigation.status)
    }

    @Test
    fun `a wrong accusation with attempts left keeps the investigation ongoing`() {
        val accusation = onLastStage().accuse(bob, ada, outline, transitionDate)

        assertEquals(Ongoing(stateDate), assertIs<Accusation.Failed>(accusation).investigation.status)
    }

    @Test
    fun `a finished investigation, solved or exhausted, is required to be finished`() {
        val exhausted = assertIs<Accusation.Exhausted>(onLastStage(failures = 2).accuse(bob, ada, outline, transitionDate)).investigation
        val solved = assertIs<Accusation.Succeeded>(onLastStage().accuse(ada, ada, outline, transitionDate)).investigation

        exhausted.requireFinished()
        solved.requireFinished()
    }

    @Test
    fun `an ongoing or canceled investigation is not finished`() {
        assertFailsWith<InvestigationNotFinished> { onLastStage(failures = 2).requireFinished() }
        assertFailsWith<InvestigationNotFinished> { onLastStage().abandon(transitionDate).requireFinished() }
    }

    @Test
    fun `a failed accusation appends the accused character and keeps the earlier ones in order`() {
        val first = assertIs<Accusation.Failed>(onLastStage().accuse(bob, ada, outline, transitionDate)).investigation
        val second = assertIs<Accusation.Failed>(first.accuse(carol, ada, outline, transitionDate)).investigation

        assertEquals(listOf(bob), first.progress.accusedCharacters)
        assertEquals(listOf(bob, carol), second.progress.accusedCharacters)
    }

    @Test
    fun `accusing a character already accused is rejected`() {
        val first = assertIs<Accusation.Failed>(onLastStage().accuse(bob, ada, outline, transitionDate)).investigation

        assertFailsWith<CharacterAlreadyAccused> { first.accuse(bob, ada, outline, transitionDate) }
    }

    @Test
    fun `the exhausting accusation appends the third character and a correct one appends nothing`() {
        val exhausted = assertIs<Accusation.Exhausted>(onLastStage(failures = 2).accuse(bob, ada, outline, transitionDate)).investigation
        val succeeded = assertIs<Accusation.Succeeded>(onLastStage().accuse(ada, ada, outline, transitionDate)).investigation

        assertEquals(listOf(bob), exhausted.progress.accusedCharacters)
        assertEquals(emptyList(), succeeded.progress.accusedCharacters)
    }

    @Test
    fun `starting the accusation on the last stage stores the date and leaves the original untouched`() {
        val investigation = onLastStage()

        val started = investigation.startAccusation(outline, transitionDate)

        assertEquals(AccusationPhaseMother.started(transitionDate), started.progress.accusation)
        assertEquals(AccusationPhaseMother.notStarted(), investigation.progress.accusation)
        assertEquals(investigation.status, started.status)
    }

    @Test
    fun `starting the accusation again is a no-op that keeps the first date`() {
        val started = onLastStage().startAccusation(outline, transitionDate)

        assertSame(started, started.startAccusation(outline, transitionDate.plusHours(1)))
    }

    @Test
    fun `starting the accusation again with an earlier clock is still a no-op`() {
        val started = onLastStage().startAccusation(outline, transitionDate)

        assertSame(started, started.startAccusation(outline, stateDate.minusMinutes(1)))
    }

    @Test
    fun `starting the accusation normalizes the date to UTC`() {
        val local = transitionDate.withOffsetSameInstant(ZoneOffset.ofHours(2))

        val started = onLastStage().startAccusation(outline, local)

        assertEquals(AccusationPhaseMother.started(transitionDate), started.progress.accusation)
    }

    @Test
    fun `starting the accusation before the last stage is rejected as stage not final`() {
        assertFailsWith<StageNotFinal> { ongoing().startAccusation(outline, transitionDate) }
    }

    @Test
    fun `starting the accusation on a finished or canceled investigation is rejected`() {
        assertFailsWith<InvestigationAlreadyFinished> { finished().startAccusation(outline, transitionDate) }
        assertFailsWith<InvestigationAlreadyCanceled> { canceled().startAccusation(outline, transitionDate) }
    }

    @Test
    fun `starting the accusation before the current status date is rejected`() {
        assertFailsWith<TransitionDateBeforeCurrentStatus> { onLastStage().startAccusation(outline, stateDate.minusMinutes(1)) }
    }

    @Test
    fun `disclosing flags only the last stage of the outline as last`() {
        val investigation = ongoing()

        fun isLast(id: StageId) = investigation.disclose(StageContentOutlineMother.random(id = id, number = StageNumberMother.of(1)), outline).isLast

        assertFalse(isLast(stage))
        assertFalse(isLast(otherStage))
        assertTrue(isLast(lastStage))
    }
}
