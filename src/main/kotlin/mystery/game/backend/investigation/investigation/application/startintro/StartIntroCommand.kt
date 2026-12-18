package mystery.game.backend.investigation.investigation.application.startintro

data class StartIntroCommand(
    val investigationId: String,
    val ownerId: String,
)
