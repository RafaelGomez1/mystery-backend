package mystery.game.backend.investigation.board.application.edit

data class EditNoteCommand(
    val investigationId: String,
    val userId: String,
    val noteId: String,
    val text: String,
)
