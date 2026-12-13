package mystery.game.backend.cases.cases.infrastructure.rest.purchase

import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseCommand
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseResult
import mystery.game.backend.infrastructure.contract.CasePurchasedResponse

class PurchaseCaseApiMapper {
    fun toCommand(
        userId: String,
        catalogueCaseId: String,
    ): PurchaseCaseCommand = PurchaseCaseCommand(ownerId = userId, catalogueCaseId = catalogueCaseId)

    fun toResponse(result: PurchaseCaseResult): CasePurchasedResponse = CasePurchasedResponse(id = result.id.value)
}
