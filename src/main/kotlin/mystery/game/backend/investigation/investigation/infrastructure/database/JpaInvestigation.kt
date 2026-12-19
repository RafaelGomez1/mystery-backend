package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.investigation.investigation.domain.StageHints
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Document(collection = "investigations")
data class JpaInvestigation(
    @Id val id: String,
    @Indexed val caseId: String,
    @Indexed val userId: String,
    @Indexed(unique = true) val displayCode: String,
    @Indexed(unique = true, sparse = true) val activeKey: String?,
    val status: String,
    val statusAt: Instant,
    val startedAt: Instant,
    val finishedAt: Instant?,
    val canceledAt: Instant?,
    val progress: JpaProgress,
)

data class JpaProgress(
    val stage: String,
    val stageHints: List<JpaStageHint>,
    val hintsUsed: Int,
    val failedAccusations: Int,
    val intro: JpaIntro,
    val revealedHints: List<JpaRevealedHint>,
    val revealedSolutions: List<String>,
    val accusationStartedAt: Instant? = null,
    val accusedCharacters: List<String> = emptyList(),
)

data class JpaIntro(
    val phase: String,
    val at: Instant?,
)

data class JpaStageHint(
    val number: Int,
    val id: String,
    val text: String,
)

data class JpaRevealedHint(
    val stage: String,
    val hint: String,
)

internal fun activeKeyOf(
    userId: UserId,
    caseId: CaseId,
): String = "${userId.value}:${caseId.value}"

private enum class StoredStatus { ONGOING, CANCELED, FINISHED }

private enum class StoredIntroPhase { NOT_STARTED, STARTED, FINISHED }

internal fun IntroPhase.toDocument(): JpaIntro =
    when (this) {
        is IntroPhase.NotStarted -> JpaIntro(StoredIntroPhase.NOT_STARTED.name, null)
        is IntroPhase.Started -> JpaIntro(StoredIntroPhase.STARTED.name, at.toInstant())
        is IntroPhase.Finished -> JpaIntro(StoredIntroPhase.FINISHED.name, at.toInstant())
    }

internal fun JpaIntro.toDomain(investigationId: String): IntroPhase {
    val stored =
        StoredIntroPhase.entries.firstOrNull { it.name == phase }
            ?: throw IllegalStateException("Stored investigation $investigationId has an unknown intro phase: $phase")
    val instant = at
    return when (stored) {
        StoredIntroPhase.NOT_STARTED -> IntroPhase.NotStarted
        StoredIntroPhase.STARTED ->
            IntroPhase.Started(
                instant?.atOffset(ZoneOffset.UTC)
                    ?: throw IllegalStateException("Stored investigation $investigationId has a started intro without a date"),
            )
        StoredIntroPhase.FINISHED ->
            IntroPhase.Finished(
                instant?.atOffset(ZoneOffset.UTC)
                    ?: throw IllegalStateException("Stored investigation $investigationId has a finished intro without a date"),
            )
    }
}

fun Investigation.toDocument(): JpaInvestigation {
    val current = status
    val stored: StoredStatus
    val at: OffsetDateTime
    when (current) {
        is InvestigationStatus.Ongoing -> {
            stored = StoredStatus.ONGOING
            at = current.since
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
        displayCode = displayCode.value,
        activeKey = if (isOngoing()) activeKeyOf(userId, caseId) else null,
        status = stored.name,
        statusAt = statusAt,
        startedAt = startedAt.toInstant(),
        finishedAt = statusAt.takeIf { stored == StoredStatus.FINISHED },
        canceledAt = statusAt.takeIf { stored == StoredStatus.CANCELED },
        progress =
            JpaProgress(
                stage = progress.currentStage.value,
                stageHints = progress.stageHints.hints.map { JpaStageHint(it.number.value, it.id.value.toString(), it.text.value) },
                hintsUsed = progress.hintsUsed.value,
                failedAccusations = progress.failedAccusations.value,
                intro = progress.intro.toDocument(),
                revealedHints = progress.revealedHints.map { JpaRevealedHint(it.stage.value, it.hint.value.toString()) },
                revealedSolutions = progress.revealedSolutions.map { it.value },
                accusationStartedAt = (progress.accusation as? AccusationPhase.Started)?.at?.toInstant(),
                accusedCharacters = progress.accusedCharacters.map { it.value },
            ),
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
        displayCode =
            DisplayCode.createOrElse(displayCode) {
                IllegalStateException("Stored investigation $id has an invalid displayCode: $displayCode")
            },
        startedAt = startedAt.atOffset(ZoneOffset.UTC),
        status =
            when (storedStatus) {
                StoredStatus.ONGOING -> InvestigationStatus.Ongoing(at)
                StoredStatus.CANCELED -> InvestigationStatus.Canceled(at)
                StoredStatus.FINISHED -> InvestigationStatus.Finished(at)
            },
        progress =
            Progress(
                currentStage =
                    StageId.createOrElse(progress.stage) {
                        IllegalStateException("Stored investigation $id has an invalid stage: ${progress.stage}")
                    },
                stageHints =
                    StageHints.createOrElse(
                        progress.stageHints.map {
                            HintOutline(
                                HintNumber.createOrElse(it.number) { IllegalStateException("Stored investigation $id has an invalid hint number: ${it.number}") },
                                HintId.createOrElse(it.id) { IllegalStateException("Stored investigation $id has an invalid stage hint: ${it.id}") },
                                HintText.createOrElse(it.text) { IllegalStateException("Stored investigation $id has an invalid hint text") },
                            )
                        },
                    ) { IllegalStateException("Stored investigation $id has invalid stage hints") },
                hintsUsed =
                    HintCount.createOrElse(progress.hintsUsed) {
                        IllegalStateException("Stored investigation $id has an invalid hintsUsed: ${progress.hintsUsed}")
                    },
                failedAccusations =
                    FailedAccusations.createOrElse(progress.failedAccusations) {
                        IllegalStateException("Stored investigation $id has an invalid failedAccusations: ${progress.failedAccusations}")
                    },
                intro = progress.intro.toDomain(id),
                revealedHints =
                    progress.revealedHints
                        .map {
                            RevealedHint(
                                StageId.createOrElse(it.stage) { IllegalStateException("Stored investigation $id has an invalid revealed stage: ${it.stage}") },
                                HintId.createOrElse(it.hint) { IllegalStateException("Stored investigation $id has an invalid revealed hint: ${it.hint}") },
                            )
                        }.toSet(),
                revealedSolutions =
                    progress.revealedSolutions
                        .map { stage ->
                            StageId.createOrElse(stage) { IllegalStateException("Stored investigation $id has an invalid revealed solution stage: $stage") }
                        }.toSet(),
                accusation =
                    progress.accusationStartedAt
                        ?.let { AccusationPhase.Started(it.atOffset(ZoneOffset.UTC)) }
                        ?: AccusationPhase.NotStarted,
                accusedCharacters =
                    progress.accusedCharacters.map { character ->
                        CharacterId.createOrElse(character) { IllegalStateException("Stored investigation $id has an invalid accused character: $character") }
                    },
            ),
    )
}
