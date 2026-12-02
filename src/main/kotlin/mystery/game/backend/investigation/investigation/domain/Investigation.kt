package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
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
    fun isActive(): Boolean =
        when (status) {
            is Ongoing -> true
            is Canceled, is Finished -> false
        }

    fun finish(at: OffsetDateTime): Investigation {
        val now = at.utc()
        return when (status) {
            is Ongoing -> {
                checkNotBeforeCurrentStatus(now)
                copy(status = Finished(now))
            }
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> this
        }
    }

    fun revealHint(
        stage: StageId,
        hint: HintId,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        if (progress.currentStage != stage) throw StageNotCurrent(id, stage)
        val revealed = RevealedHint(stage, hint)
        return if (revealed in progress.revealedHints) {
            this
        } else {
            copy(progress = progress.copy(hintsUsed = progress.hintsUsed.next(), revealedHints = progress.revealedHints + revealed))
        }
    }

    fun revealSolution(
        stage: StageId,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        return if (stage != progress.currentStage || stage in progress.revealedSolutions) {
            this
        } else {
            copy(progress = progress.copy(revealedSolutions = progress.revealedSolutions + stage))
        }
    }

    fun unlockStage(
        stage: StageId,
        outline: CaseOutline,
        at: OffsetDateTime,
    ): Investigation {
        requireOngoing()
        checkNotBeforeCurrentStatus(at.utc())
        if (stage != progress.currentStage) return this
        val next = outline.requireStageAfter(caseId, progress.currentStage)
        if (progress.currentStage !in progress.revealedSolutions) throw SolutionNotRevealed(id, progress.currentStage)
        return copy(progress = progress.copy(currentStage = next))
    }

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

        fun start(
            id: InvestigationId,
            caseId: CaseId,
            userId: UserId,
            displayCode: DisplayCode,
            firstStage: StageId,
            at: OffsetDateTime,
        ): Investigation {
            val now = at.utc()
            return Investigation(id, caseId, userId, displayCode, now, Ongoing(now), Progress(firstStage, HintCount.zero()))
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
