package mystery.game.backend.cases.cases.infrastructure.rest.purchase

import mystery.game.backend.infrastructure.api.PurchaseCatalogueCaseApi
import mystery.game.backend.infrastructure.contract.CasePurchasedResponse
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseCommandHandler
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseResult
import mystery.game.backend.shared.rest.respondWithStatus
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class PurchaseCaseController(
    private val handler: PurchaseCaseCommandHandler,
) : PurchaseCatalogueCaseApi {
    private val mapper = PurchaseCaseApiMapper()

    override suspend fun purchaseCatalogueCase(catalogueCaseId: String): CasePurchasedResponse {
        val result = handler.handle(mapper.toCommand(authenticatedUserId(), catalogueCaseId))
        when (result) {
            is PurchaseCaseResult.Purchased -> Unit
            is PurchaseCaseResult.AlreadyPurchased -> respondWithStatus(HttpStatus.OK)
        }
        return mapper.toResponse(result)
    }
}
