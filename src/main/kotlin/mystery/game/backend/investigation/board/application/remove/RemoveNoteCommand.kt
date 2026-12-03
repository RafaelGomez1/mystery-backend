package mystery.game.backend.investigation.board.application.remove

data class RemoveNoteCommand(
    val investigationId: String,
    val userId: String,
    val noteId: String,
)
