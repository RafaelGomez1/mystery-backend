package mystery.game.backend.investigation.investigation.infrastructure.rest.solve

import mystery.game.backend.infrastructure.contract.SolveInvestigationRequest
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommand

class SolveInvestigationApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
        request: SolveInvestigationRequest,
    ): SolveInvestigationCommand =
        SolveInvestigationCommand(investigationId = investigationId, characterId = request.characterId, userId = userId)
}
