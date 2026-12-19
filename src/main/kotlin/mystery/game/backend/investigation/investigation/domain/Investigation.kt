package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.shared.id.UserId
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class Investigation private constructor(
    val id: InvestigationId,
    val caseId: CaseId,
    val userId: UserId,
    val displayCode: DisplayCode,
    val startedAt: OffsetDateTime,
    val status: InvestigationStatus,
    val progress: Progress,
) {
    fun isOngoing(): Boolean =
        when (status) {
            is Ongoing -> true
            is Canceled, is Finished -> false
        }

    fun isReadableAt(at: OffsetDateTime): Boolean =
        when (status) {
            is Ongoing -> true
            is Finished -> at.isBefore(status.at.plus(READABLE_AFTER_FINISH))
            is Canceled -> false
        }

    fun abandon(at: OffsetDateTime): Investigation {
        val now = at.utc()
        return when (status) {
            is Ongoing -> {
                checkNotBeforeCurrentStatus(now)
                copy(status = Canceled(now))
            }
            is Canceled -> this
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    fun accuse(
        character: CharacterId,
        culprit: CharacterId,
        outline: CaseOutline,
        at: OffsetDateTime,
    ): Accusation {
        requireOngoing()
        val now = at.utc()
        checkNotBeforeCurrentStatus(now)
        if (!outline.isLastStage(progress.currentStage)) throw StageNotFinal(id, progress.currentStage)
        if (character in progress.accusedCharacters) throw CharacterAlreadyAccused(id, character)
        if (character == culprit) return Accusation.Succeeded(copy(status = Finished(now)))
        val failed = progress.failedAccusations.next()
        val withFailure = progress.copy(failedAccusations = failed, accusedCharacters = progress.accusedCharacters + character)
        return if (failed.isExhausted()) {
            Accusation.Exhausted(copy(status = Finished(now), progress = withFailure))
        } else {
            Accusation.Failed(copy(progress = withFailure))
        }
    }

    fun startAccusation(
        outline: CaseOutline,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        if (progress.accusation is AccusationPhase.Started) return this
        val now = at.utc()
        checkNotBeforeCurrentStatus(now)
        if (!outline.isLastStage(progress.currentStage)) throw StageNotFinal(id, progress.currentStage)
        return copy(progress = progress.copy(accusation = AccusationPhase.Started(now)))
    }

    fun requireFinished() {
        if (status !is Finished) throw InvestigationNotFinished(id)
    }

    fun revealHint(
        stage: StageId,
        hint: HintId,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        if (progress.currentStage != stage) throw StageNotCurrent(id, stage)
        if (hint !in progress.stageHints) throw HintNotFound(stage, hint)
        val revealed = RevealedHint(stage, hint)
        if (revealed in progress.revealedHints) return this
        val previous = progress.stageHints.before(hint)
        if (previous != null && RevealedHint(stage, previous.id) !in progress.revealedHints) throw HintOutOfOrder(id, hint)
        return copy(progress = progress.copy(hintsUsed = progress.hintsUsed.next(), revealedHints = progress.revealedHints + revealed))
    }

    fun revealSolution(
        stage: StageId,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        return if (progress.intro !is IntroPhase.Finished || stage != progress.currentStage || stage in progress.revealedSolutions) {
            this
        } else {
            copy(progress = progress.copy(revealedSolutions = progress.revealedSolutions + stage))
        }
    }

    fun startIntro(at: OffsetDateTime): Investigation {
        requireOngoing()
        val now = at.utc()
        checkNotBeforeCurrentStatus(now)
        if (progress.intro !is IntroPhase.NotStarted) return this
        return copy(progress = progress.copy(intro = IntroPhase.Started(now)))
    }

    fun finishIntro(
        outline: CaseOutline,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        val now = at.utc()
        checkNotBeforeCurrentStatus(now)
        if (progress.intro is IntroPhase.Finished) return this
        val first = outline.firstStage()
        return copy(progress = progress.copy(currentStage = first.id, stageHints = first.hints, intro = IntroPhase.Finished(now)))
    }

    fun unlockStage(
        stage: StageId,
        outline: CaseOutline,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        if (progress.intro !is IntroPhase.Finished) throw IntroNotFinished(id)
        if (stage != progress.currentStage) return this
        val next = outline.requireStageAfter(caseId, progress.currentStage)
        if (progress.currentStage !in progress.revealedSolutions) throw SolutionNotRevealed(id, progress.currentStage)
        return copy(progress = progress.copy(currentStage = next.id, stageHints = next.hints))
    }

    fun disclose(
        content: StageContentOutline,
        outline: CaseOutline,
    ): DisclosedStage.Challenge {
        val solutionRevealed = content.id in progress.revealedSolutions
        return DisclosedStage.Challenge(
            id = content.id,
            number = content.number,
            title = content.title,
            isLast = outline.isLastStage(content.id),
            challenge =
                when (val challenge = content.challenge) {
                    is ChallengeOutline.Question ->
                        DisclosedChallenge.Question(
                            challenge.text,
                            challenge.solution.takeIf { solutionRevealed },
                            challenge.walkthrough.takeIf { solutionRevealed },
                        )
                    is ChallengeOutline.CulpritSelection ->
                        DisclosedChallenge.CulpritSelection(challenge.walkthrough.takeIf { solutionRevealed })
                },
            hints =
                progress.stageHints.hints.map {
                    DisclosedHint(it.number, it.id, it.text, revealed = RevealedHint(content.id, it.id) in progress.revealedHints)
                },
        )
    }

    fun discloseIntro(outline: CaseOutline): DisclosedStage.Intro =
        DisclosedStage.Intro(outline.intro.id, outline.intro.title, progress.intro)

    fun inviteExpiresAt(at: OffsetDateTime): OffsetDateTime =
        when (status) {
            is Ongoing -> at.utc().plus(INVITE_VALIDITY)
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> throw InvestigationAlreadyFinished(id)
        }

    private fun requireOngoing() {
        when (status) {
            is Ongoing -> Unit
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    private fun checkNotBeforeCurrentStatus(at: OffsetDateTime) {
        val current = status.date()
        if (at.isBefore(current)) throw TransitionDateBeforeCurrentStatus(id, at, current)
    }

    companion object {
        val INVITE_VALIDITY: Duration = Duration.ofMinutes(10)
        val READABLE_AFTER_FINISH: Duration = Duration.ofMinutes(15)

        fun start(
            id: InvestigationId,
            caseId: CaseId,
            userId: UserId,
            displayCode: DisplayCode,
            intro: IntroOutline,
            at: OffsetDateTime,
        ): Investigation {
            val now = at.utc()
            return Investigation(id, caseId, userId, displayCode, now, Ongoing(now), Progress(intro.id, StageHints.none(), HintCount.zero(), FailedAccusations.none(), IntroPhase.NotStarted))
        }

        fun restore(
            id: InvestigationId,
            caseId: CaseId,
            userId: UserId,
            displayCode: DisplayCode,
            startedAt: OffsetDateTime,
            status: InvestigationStatus,
            progress: Progress,
        ): Investigation {
            val normalized = status.withDate(status.date().utc())
            val start = startedAt.utc()
            check(!normalized.date().isBefore(start)) { "Stored status date ${normalized.date()} is before startedAt $start" }
            return Investigation(id, caseId, userId, displayCode, start, normalized, progress)
        }

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)

        private fun InvestigationStatus.date(): OffsetDateTime =
            when (this) {
                is Ongoing -> since
                is Canceled -> at
                is Finished -> at
            }

        private fun InvestigationStatus.withDate(date: OffsetDateTime): InvestigationStatus =
            when (this) {
                is Ongoing -> copy(since = date)
                is Canceled -> copy(at = date)
                is Finished -> copy(at = date)
            }
    }
}
