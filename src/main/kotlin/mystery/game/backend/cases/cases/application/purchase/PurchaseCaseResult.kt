package mystery.game.backend.cases.cases.application.purchase

import mystery.game.backend.shared.id.CaseId

sealed interface PurchaseCaseResult {
    val id: CaseId

    data class Purchased(override val id: CaseId) : PurchaseCaseResult

    data class AlreadyPurchased(override val id: CaseId) : PurchaseCaseResult
}
