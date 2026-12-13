package mystery.game.backend.cases.cases.application.purchase

data class PurchaseCaseCommand(
    val ownerId: String,
    val catalogueCaseId: String,
)
