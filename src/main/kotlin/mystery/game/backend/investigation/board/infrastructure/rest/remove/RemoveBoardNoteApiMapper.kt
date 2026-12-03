package mystery.game.backend.investigation.board.infrastructure.rest.remove

import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommand

class RemoveBoardNoteApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
        noteId: String,
    ): RemoveNoteCommand = RemoveNoteCommand(investigationId = investigationId, userId = userId, noteId = noteId)
}
