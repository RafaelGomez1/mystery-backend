package mystery.game.backend.investigation.investigation.infrastructure.database

import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import java.time.Instant

@Document(collection = "investigations")
data class LegacyJpaInvestigation(
    @Id val id: String,
    val caseId: String,
    val userId: String,
    val displayCode: String,
    val activeKey: String?,
    val status: String,
    val statusAt: Instant,
    val startedAt: Instant,
    val finishedAt: Instant?,
    val canceledAt: Instant?,
    val progress: LegacyJpaProgress,
)

data class LegacyJpaProgress(
    val stage: String,
    val hintsUsed: Int,
    val revealedHints: List<JpaRevealedHint>,
    val revealedSolutions: List<String>,
)

interface LegacyJpaInvestigationRepository : CoroutineCrudRepository<LegacyJpaInvestigation, String>

fun JpaInvestigation.asStoredBeforeFailedAccusations(): LegacyJpaInvestigation =
    LegacyJpaInvestigation(
        id = id,
        caseId = caseId,
        userId = userId,
        displayCode = displayCode,
        activeKey = activeKey,
        status = status,
        statusAt = statusAt,
        startedAt = startedAt,
        finishedAt = finishedAt,
        canceledAt = canceledAt,
        progress = LegacyJpaProgress(progress.stage, progress.hintsUsed, progress.revealedHints, progress.revealedSolutions),
    )
