package mystery.game.backend.cases.cases.infrastructure.rest.create

import mystery.game.backend.infrastructure.api.CreateCaseApi
import mystery.game.backend.infrastructure.contract.CaseCreatedResponse
import mystery.game.backend.infrastructure.contract.CreateCaseRequest
import mystery.game.backend.cases.cases.application.create.CreateCaseCommandHandler
import mystery.game.backend.cases.cases.application.create.CreateCaseResult
import mystery.game.backend.shared.rest.respondWithStatus
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class CreateCaseController(
    private val handler: CreateCaseCommandHandler,
) : CreateCaseApi {
    private val mapper = CreateCaseApiMapper()

    override suspend fun createCase(createCaseRequest: CreateCaseRequest): CaseCreatedResponse {
        val result = handler.handle(mapper.toCommand(authenticatedUserId(), createCaseRequest))
        when (result) {
            is CreateCaseResult.Created -> Unit
            is CreateCaseResult.AlreadyCreated -> respondWithStatus(HttpStatus.OK)
        }
        return mapper.toResponse(result)
    }
}
