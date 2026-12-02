package mystery.game.backend.investigation.investigation.application.issueinvite

data class IssueInviteCodeCommand(
    val investigationId: String,
    val userId: String,
)
