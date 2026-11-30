package mystery.game.backend.investigation.investigation.infrastructure.persistence

import mystery.game.backend.investigation.investigation.domain.CaseId
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationId
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.StageId
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Stored shape of an [Investigation]. Null fields are not written (Spring Data MongoDB skips null properties).
 *
 * `status` + `statusAt` are the source of truth for the status. `finishedAt` (only when FINISHED) and `canceledAt`
 * (only when CANCELED) exist so that someone reading the collection sees when it ended; `toDomain()` ignores them.
 */
@Document(collection = "investigations")
data class JpaInvestigation(
    @Id val id: String,
    @Indexed val caseId: String,
    @Indexed val userId: String,
    val status: String,
    val statusAt: Instant,
    val startedAt: Instant,
    val finishedAt: Instant?,
    val canceledAt: Instant?,
    val progress: JpaProgress,
)

data class JpaProgress(
    val stage: String,
    val hintsUsed: Int,
)

// Discriminator values of the stored status. Private: only this file knows how the status is stored.
private enum class StoredStatus { ONGOING, PAUSED, CANCELED, FINISHED }

fun Investigation.toDocument(): JpaInvestigation {
    val current = status
    val stored: StoredStatus
    val at: OffsetDateTime
    when (current) {
        is InvestigationStatus.Ongoing -> {
            stored = StoredStatus.ONGOING
            at = current.since
        }
        is InvestigationStatus.Paused -> {
            stored = StoredStatus.PAUSED
            at = current.at
        }
        is InvestigationStatus.Canceled -> {
            stored = StoredStatus.CANCELED
            at = current.at
        }
        is InvestigationStatus.Finished -> {
            stored = StoredStatus.FINISHED
            at = current.at
        }
    }
    val statusAt = at.toInstant()
    return JpaInvestigation(
        id = id.value.toString(),
        caseId = caseId.value.toString(),
        userId = userId.value.toString(),
        status = stored.name,
        statusAt = statusAt,
        startedAt = startedAt.toInstant(),
        finishedAt = statusAt.takeIf { stored == StoredStatus.FINISHED },
        canceledAt = statusAt.takeIf { stored == StoredStatus.CANCELED },
        progress = JpaProgress(stage = progress.currentStage.value, hintsUsed = progress.hintsUsed.value),
    )
}

fun JpaInvestigation.toDomain(): Investigation {
    val storedStatus =
        StoredStatus.entries.firstOrNull { it.name == status }
            ?: throw IllegalStateException("Stored investigation $id has an unknown status: $status")
    val at = statusAt.atOffset(ZoneOffset.UTC)
    return Investigation.restore(
        id = InvestigationId.createOrElse(id) { IllegalStateException("Stored investigation has an invalid id: $id") },
        caseId = CaseId.createOrElse(caseId) { IllegalStateException("Stored investigation $id has an invalid caseId: $caseId") },
        userId = UserId.createOrElse(userId) { IllegalStateException("Stored investigation $id has an invalid userId: $userId") },
        startedAt = startedAt.atOffset(ZoneOffset.UTC),
        status =
            when (storedStatus) {
                StoredStatus.ONGOING -> InvestigationStatus.Ongoing(at)
                StoredStatus.PAUSED -> InvestigationStatus.Paused(at)
                StoredStatus.CANCELED -> InvestigationStatus.Canceled(at)
                StoredStatus.FINISHED -> InvestigationStatus.Finished(at)
            },
        progress =
            Progress(
                currentStage =
                    StageId.createOrElse(progress.stage) {
                        IllegalStateException("Stored investigation $id has an invalid stage: ${progress.stage}")
                    },
                hintsUsed =
                    HintCount.createOrElse(progress.hintsUsed) {
                        IllegalStateException("Stored investigation $id has an invalid hintsUsed: ${progress.hintsUsed}")
                    },
            ),
    )
}
