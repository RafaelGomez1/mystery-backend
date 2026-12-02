package mystery.game.backend.investigation.members.application.remove

data class RemoveMemberCommand(
    val investigationId: String,
    val memberId: String,
    val userId: String,
)
