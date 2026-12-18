package mystery.game.backend.investigation.investigation.infrastructure.rest.find

import mystery.game.backend.infrastructure.contract.CulpritSelectionStageChallengeResponse
import mystery.game.backend.infrastructure.contract.CurrentStageResponse
import mystery.game.backend.infrastructure.contract.CurrentStageVariantResponse
import mystery.game.backend.infrastructure.contract.IntroStageResponse
import mystery.game.backend.infrastructure.contract.InvestigationStateResponse
import mystery.game.backend.infrastructure.contract.QuestionStageChallengeResponse
import mystery.game.backend.infrastructure.contract.StageChallengeResponse
import mystery.game.backend.infrastructure.contract.StageHintResponse
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQuery
import mystery.game.backend.investigation.investigation.application.find.InvestigationState
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.DisclosedChallenge
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import mystery.game.backend.infrastructure.contract.InvestigationStatus as ApiInvestigationStatus

class FindInvestigationApiMapper {
    fun toQuery(
        investigationId: String,
        participant: ParticipantAuthentication,
    ): FindInvestigationQuery = FindInvestigationQuery(investigationId = investigationId, ownerId = participant.ownerId)

    fun toResponse(
        state: InvestigationState,
        role: ParticipantRole,
    ): InvestigationStateResponse {
        val withProgress = role.seesProgress()
        return InvestigationStateResponse(
            id = state.id.value,
            caseId = state.caseId.value,
            status = state.status.toApi(),
            startedAt = state.startedAt,
            currentStage = state.stage.toResponse(state.totalStages, withProgress, role),
            hintsUsed = if (withProgress) state.hintsUsed.value else null,
            accusationAttemptsLeft = if (withProgress) state.accusationAttemptsLeft.value else null,
            accusationStartedAt = if (withProgress) (state.accusation as? AccusationPhase.Started)?.at else null,
            accusedCharacters = if (withProgress) state.accusedCharacters.map { it.value } else null,
        )
    }

    private fun ParticipantRole.seesProgress(): Boolean =
        when (this) {
            ParticipantRole.LEAD, ParticipantRole.DISPLAY -> true
            ParticipantRole.DETECTIVE -> false
        }

    private fun ParticipantRole.seesSolutionOf(stage: DisclosedStage.Challenge): Boolean =
        when (this) {
            ParticipantRole.LEAD, ParticipantRole.DISPLAY -> true
            ParticipantRole.DETECTIVE -> !stage.isLast
        }

    private fun DisclosedStage.toResponse(
        totalStages: Int,
        withProgress: Boolean,
        role: ParticipantRole,
    ): CurrentStageVariantResponse =
        when (this) {
            is DisclosedStage.Challenge -> toResponse(totalStages, withProgress, withSolution = role.seesSolutionOf(this))
            is DisclosedStage.Intro -> toResponse()
        }

    private fun DisclosedStage.Intro.toResponse(): IntroStageResponse =
        IntroStageResponse(
            id = id.value,
            title = title.value,
            phase =
                when (phase) {
                    is IntroPhase.NotStarted -> IntroStageResponse.Phase.NOT_STARTED
                    is IntroPhase.Started -> IntroStageResponse.Phase.STARTED
                    is IntroPhase.Finished -> error("A finished intro is never the current stage")
                },
        )

    private fun DisclosedStage.Challenge.toResponse(
        totalStages: Int,
        withProgress: Boolean,
        withSolution: Boolean,
    ): CurrentStageResponse =
        CurrentStageResponse(
            id = id.value,
            number = number.value,
            title = title.value,
            totalStages = totalStages,
            isLastStage = isLast,
            challenge = challenge.toResponse(),
            hints = hintResponses(withProgress),
            solution = if (withSolution) challenge.solution() else null,
            walkthrough = if (withSolution) challenge.walkthrough() else null,
            solutionRevealed = if (withSolution) challenge.solution() != null else null,
        )

    private fun DisclosedStage.Challenge.hintResponses(withProgress: Boolean): List<StageHintResponse> =
        hints
            .filter { withProgress || it.revealed }
            .map { StageHintResponse(id = it.id.value, number = it.number.value, text = it.text.value, revealed = if (withProgress) it.revealed else null) }

    private fun DisclosedChallenge.toResponse(): StageChallengeResponse =
        when (this) {
            is DisclosedChallenge.Question -> QuestionStageChallengeResponse(text = text.value)
            is DisclosedChallenge.CulpritSelection -> CulpritSelectionStageChallengeResponse()
        }

    private fun DisclosedChallenge.solution(): String? =
        when (this) {
            is DisclosedChallenge.Question -> solution?.value
            is DisclosedChallenge.CulpritSelection -> walkthrough?.value
        }

    private fun DisclosedChallenge.walkthrough(): String? =
        when (this) {
            is DisclosedChallenge.Question -> walkthrough?.value
            is DisclosedChallenge.CulpritSelection -> walkthrough?.value
        }

    private fun InvestigationStatus.toApi(): ApiInvestigationStatus =
        when (this) {
            is InvestigationStatus.Ongoing -> ApiInvestigationStatus.ONGOING
            is InvestigationStatus.Canceled -> ApiInvestigationStatus.CANCELED
            is InvestigationStatus.Finished -> ApiInvestigationStatus.FINISHED
        }
}
