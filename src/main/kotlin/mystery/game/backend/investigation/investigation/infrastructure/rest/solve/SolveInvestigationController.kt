package mystery.game.backend.investigation.investigation.infrastructure.rest.solve

import mystery.game.backend.infrastructure.api.SolveInvestigationApi
import mystery.game.backend.infrastructure.contract.SolveInvestigationRequest
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class SolveInvestigationController(
    private val handler: SolveInvestigationCommandHandler,
) : SolveInvestigationApi {
    private val mapper = SolveInvestigationApiMapper()

    override suspend fun solveInvestigation(
        investigationId: String,
        solveInvestigationRequest: SolveInvestigationRequest,
    ) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId(), solveInvestigationRequest))
    }
}
