package mystery.game.backend.investigation.investigation.infrastructure.rest.create

import mystery.game.backend.infrastructure.api.CreateInvestigationApi
import mystery.game.backend.infrastructure.contract.CreateInvestigationRequest
import mystery.game.backend.infrastructure.contract.InvestigationResponse
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class CreateInvestigationController(
    private val handler: CreateInvestigationCommandHandler,
) : CreateInvestigationApi {
    private val mapper = CreateInvestigationApiMapper()

    override suspend fun createInvestigation(createInvestigationRequest: CreateInvestigationRequest): InvestigationResponse =
        mapper.toResponse(handler.handle(mapper.toCommand(createInvestigationRequest, authenticatedUserId())))
}
