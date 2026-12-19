package mystery.game.backend.shared.observability

import io.micrometer.core.instrument.MeterRegistry
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime

class InvestigationObservability(
    registry: MeterRegistry,
) : MetricRecorder(registry) {
    fun recordInvestigationStarted(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
    ) = incrementCounter(INVESTIGATION_STARTED, investigation(investigationId), user(userId), case(caseReference))

    fun recordMemberJoined(
        investigationId: InvestigationId,
        caseReference: CaseReference,
    ) = incrementCounter(INVESTIGATION_MEMBER_JOINED, investigation(investigationId), case(caseReference))

    fun recordDisplayJoined(
        investigationId: InvestigationId,
        caseReference: CaseReference,
    ) = incrementCounter(INVESTIGATION_DISPLAY_JOINED, investigation(investigationId), case(caseReference))

    fun recordHintUsed(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
        stageId: StageId,
    ) = incrementCounter(INVESTIGATION_HINT_USED, investigation(investigationId), user(userId), case(caseReference), stage(stageId))

    fun recordSolutionRevealed(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
        stageId: StageId,
    ) = incrementCounter(INVESTIGATION_SOLUTION_REVEALED, investigation(investigationId), user(userId), case(caseReference), stage(stageId))

    fun recordStageUnlocked(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
        stageId: StageId,
    ) = incrementCounter(INVESTIGATION_STAGE_UNLOCKED, investigation(investigationId), user(userId), case(caseReference), stage(stageId))

    fun recordIntroStarted(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
    ) = incrementCounter(INVESTIGATION_INTRO_STARTED, investigation(investigationId), user(userId), case(caseReference))

    fun recordIntroFinished(
        investigationId: InvestigationId,
        userId: UserId,
        caseReference: CaseReference,
    ) = incrementCounter(INVESTIGATION_INTRO_FINISHED, investigation(investigationId), user(userId), case(caseReference))

    fun recordInvestigationSolved(
        investigationId: InvestigationId,
        userId: UserId,
        solvedAt: OffsetDateTime,
        attemptsRemaining: Int,
    ) = incrementCounter(
        INVESTIGATION_SOLVED,
        investigation(investigationId),
        user(userId),
        SOLVED_AT_TAG to solvedAt.toString(),
        ATTEMPTS_REMAINING_TAG to attemptsRemaining.toString(),
    )

    fun recordInvestigationNotSolved(
        investigationId: InvestigationId,
        userId: UserId,
        solvedAt: OffsetDateTime,
    ) = incrementCounter(INVESTIGATION_NOT_SOLVED, investigation(investigationId), user(userId), SOLVED_AT_TAG to solvedAt.toString())

    fun recordInvestigationAbandoned(
        investigationId: InvestigationId,
        userId: UserId,
        abandonedAt: OffsetDateTime,
    ) = incrementCounter(INVESTIGATION_ABANDONED, investigation(investigationId), user(userId), ABANDONED_AT_TAG to abandonedAt.toString())

    private fun investigation(id: InvestigationId) = INVESTIGATION_ID_TAG to id.value.toString()

    private fun user(id: UserId) = USER_ID_TAG to id.value.toString()

    private fun case(reference: CaseReference) = CASE_REFERENCE_TAG to reference.value

    private fun stage(id: StageId) = STAGE_ID_TAG to id.value

    private companion object {
        const val INVESTIGATION_STARTED = "mystery.investigations.started"
        const val INVESTIGATION_MEMBER_JOINED = "mystery.investigations.member-joined"
        const val INVESTIGATION_DISPLAY_JOINED = "mystery.investigations.display-joined"
        const val INVESTIGATION_HINT_USED = "mystery.investigations.hint-used"
        const val INVESTIGATION_SOLUTION_REVEALED = "mystery.investigations.solution-revealed"
        const val INVESTIGATION_STAGE_UNLOCKED = "mystery.investigations.stage-unlocked"
        const val INVESTIGATION_INTRO_STARTED = "mystery.investigations.intro-started"
        const val INVESTIGATION_INTRO_FINISHED = "mystery.investigations.intro-finished"
        const val INVESTIGATION_SOLVED = "mystery.investigations.solved"
        const val INVESTIGATION_NOT_SOLVED = "mystery.investigations.not-solved"
        const val INVESTIGATION_ABANDONED = "mystery.investigations.abandoned"

        const val INVESTIGATION_ID_TAG = "investigation-id"
        const val USER_ID_TAG = "user-id"
        const val CASE_REFERENCE_TAG = "case-reference"
        const val STAGE_ID_TAG = "stage-id"
        const val SOLVED_AT_TAG = "solved-at"
        const val ABANDONED_AT_TAG = "abandoned-at"
        const val ATTEMPTS_REMAINING_TAG = "attempts-remaining"
    }
}
