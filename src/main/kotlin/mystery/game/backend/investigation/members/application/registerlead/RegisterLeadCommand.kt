package mystery.game.backend.investigation.members.application.registerlead

data class RegisterLeadCommand(
    val investigationId: String,
    val userId: String,
    val existingToken: String?,
)
