package mystery.game.backend.investigation.investigation.application.find

data class FindInvestigationQuery(
    val investigationId: String,
    val ownerId: String,
)
