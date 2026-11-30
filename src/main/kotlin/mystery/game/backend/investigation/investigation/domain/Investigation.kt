package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Canceled
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Paused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationPaused
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * One user's attempt at solving a case: where they are, how many hints they used and when it started and ended.
 *
 * Transitions: repeating the current one is a no-op (no new date, no event); Finished and Canceled are terminal;
 * progress only moves while Ongoing. All dates are normalized to UTC and truncated to milliseconds.
 */
class Investigation private constructor(
    val id: InvestigationId,
    val caseId: CaseId,
    val userId: UserId,
    val startedAt: OffsetDateTime,
    status: InvestigationStatus,
    progress: Progress,
) {
    var status: InvestigationStatus = status
        private set

    var progress: Progress = progress
        private set

    fun pause(at: OffsetDateTime) {
        val now = at.utc()
        when (status) {
            is Ongoing -> {
                checkNotBeforeCurrentStatus(now)
                status = Paused(now)
            }
            is Paused -> Unit
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    fun resume(at: OffsetDateTime) {
        val now = at.utc()
        when (status) {
            is Ongoing -> Unit
            is Paused -> {
                checkNotBeforeCurrentStatus(now)
                status = Ongoing(now)
            }
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    fun cancel(at: OffsetDateTime) {
        val now = at.utc()
        when (status) {
            is Ongoing, is Paused -> {
                checkNotBeforeCurrentStatus(now)
                status = Canceled(now)
            }
            is Canceled -> Unit
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    fun finish(at: OffsetDateTime) {
        val now = at.utc()
        when (status) {
            is Ongoing -> {
                checkNotBeforeCurrentStatus(now)
                status = Finished(now)
            }
            is Paused -> throw InvestigationPaused(id)
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> Unit
        }
    }

    fun advanceTo(
        stage: StageId,
        at: OffsetDateTime,
    ) {
        val now = at.utc()
        requireOngoing()
        checkNotBeforeCurrentStatus(now)
        val from = progress.currentStage
        if (from == stage) return
        progress = progress.copy(currentStage = stage)
    }

    fun useHint(at: OffsetDateTime) {
        val now = at.utc()
        requireOngoing()
        checkNotBeforeCurrentStatus(now)
        progress = progress.copy(hintsUsed = progress.hintsUsed.next())
    }

    private fun requireOngoing() {
        when (status) {
            is Ongoing -> Unit
            is Paused -> throw InvestigationPaused(id)
            is Canceled -> throw InvestigationAlreadyCanceled(id)
            is Finished -> throw InvestigationAlreadyFinished(id)
        }
    }

    // A date earlier than the current state means a wrong clock: a programming error, not a business failure.
    private fun checkNotBeforeCurrentStatus(at: OffsetDateTime) {
        val current =
            when (val s = status) {
                is Ongoing -> s.since
                is Paused -> s.at
                is Canceled -> s.at
                is Finished -> s.at
            }
        check(!at.isBefore(current)) { "Transition date $at is before the current state date $current" }
    }

    override fun equals(other: Any?): Boolean =
        other is Investigation &&
            id == other.id &&
            caseId == other.caseId &&
            userId == other.userId &&
            startedAt == other.startedAt &&
            status == other.status &&
            progress == other.progress

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String =
        "Investigation(id=${id.value}, caseId=${caseId.value}, userId=${userId.value}, startedAt=$startedAt, " +
            "status=$status, progress=$progress)"

    companion object {
        fun start(
            id: InvestigationId,
            caseId: CaseId,
            userId: UserId,
            initialStage: StageId,
            at: OffsetDateTime,
        ): Investigation {
            val now = at.utc()
            return Investigation(id, caseId, userId, now, Ongoing(now), Progress(initialStage, HintCount.zero()))
        }

        /** Rebuilds a stored investigation. */
        fun restore(
            id: InvestigationId,
            caseId: CaseId,
            userId: UserId,
            startedAt: OffsetDateTime,
            status: InvestigationStatus,
            progress: Progress,
        ): Investigation {
            val normalized =
                when (status) {
                    is Ongoing -> Ongoing(status.since.utc())
                    is Paused -> Paused(status.at.utc())
                    is Canceled -> Canceled(status.at.utc())
                    is Finished -> Finished(status.at.utc())
                }
            val start = startedAt.utc()
            val statusDate =
                when (normalized) {
                    is Ongoing -> normalized.since
                    is Paused -> normalized.at
                    is Canceled -> normalized.at
                    is Finished -> normalized.at
                }
            check(!statusDate.isBefore(start)) { "Stored status date $statusDate is before startedAt $start" }
            return Investigation(id, caseId, userId, start, normalized, progress)
        }

        // UTC and whole milliseconds: the precision MongoDB stores, so a saved and reloaded aggregate is equal.
        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
