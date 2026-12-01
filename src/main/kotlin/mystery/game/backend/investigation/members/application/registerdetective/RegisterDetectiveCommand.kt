package mystery.game.backend.investigation.members.application.registerdetective

data class RegisterDetectiveCommand(val investigationId: String, val inviteCode: String)
