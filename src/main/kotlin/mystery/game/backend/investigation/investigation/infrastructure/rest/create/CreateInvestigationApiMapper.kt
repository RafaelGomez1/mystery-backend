package mystery.game.backend.investigation.investigation.infrastructure.rest.create

import mystery.game.backend.infrastructure.contract.CreateInvestigationRequest
import mystery.game.backend.infrastructure.contract.InvestigationProgress
import mystery.game.backend.infrastructure.contract.InvestigationResponse
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommand
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.infrastructure.contract.InvestigationStatus as ApiInvestigationStatus

class CreateInvestigationApiMapper {
    fun toCommand(
        request: CreateInvestigationRequest,
        userId: String,
    ): CreateInvestigationCommand = CreateInvestigationCommand(caseId = request.caseId, userId = userId)

    fun toResponse(result: CreateInvestigationResult): InvestigationResponse {
        val investigation = result.investigation
        return InvestigationResponse(
            id = investigation.id.value,
            caseId = investigation.caseId.value,
            userId = investigation.userId.value,
            displayCode = investigation.displayCode.value,
            status = investigation.status.toApi(),
            startedAt = investigation.startedAt,
            progress =
                InvestigationProgress(
                    stage = investigation.progress.currentStage.value,
                    hintsUsed = investigation.progress.hintsUsed.value,
                ),
        )
    }

    private fun InvestigationStatus.toApi(): ApiInvestigationStatus =
        when (this) {
            is InvestigationStatus.Ongoing -> ApiInvestigationStatus.ONGOING
            is InvestigationStatus.Paused -> ApiInvestigationStatus.PAUSED
            is InvestigationStatus.Canceled -> ApiInvestigationStatus.CANCELED
            is InvestigationStatus.Finished -> ApiInvestigationStatus.FINISHED
        }
}
