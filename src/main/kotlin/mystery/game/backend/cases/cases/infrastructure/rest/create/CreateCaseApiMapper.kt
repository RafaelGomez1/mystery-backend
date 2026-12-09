package mystery.game.backend.cases.cases.infrastructure.rest.create

import mystery.game.backend.cases.cases.application.create.CreateCaseCommand
import mystery.game.backend.cases.cases.application.create.CreateCaseResult
import mystery.game.backend.infrastructure.contract.CaseCreatedResponse
import mystery.game.backend.infrastructure.contract.CreateCaseRequest

class CreateCaseApiMapper {
    fun toCommand(
        userId: String,
        request: CreateCaseRequest,
    ): CreateCaseCommand = CreateCaseCommand(ownerId = userId, caseReference = request.caseReference)

    fun toResponse(result: CreateCaseResult): CaseCreatedResponse = CaseCreatedResponse(id = result.id.value)
}
