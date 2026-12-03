package mystery.game.backend.investigation.board.application.add

data class AddNoteCommand(
    val investigationId: String,
    val userId: String,
    val noteId: String,
    val text: String,
    val characterId: String?,
)
