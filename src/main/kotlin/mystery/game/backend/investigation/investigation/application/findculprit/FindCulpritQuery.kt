package mystery.game.backend.investigation.investigation.application.findculprit

data class FindCulpritQuery(
    val investigationId: String,
    val ownerId: String,
)
