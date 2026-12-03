package mystery.game.backend.investigation.board.infrastructure.rest.edit

import mystery.game.backend.infrastructure.contract.EditBoardNoteRequest
import mystery.game.backend.investigation.board.application.edit.EditNoteCommand

class EditBoardNoteApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
        noteId: String,
        request: EditBoardNoteRequest,
    ): EditNoteCommand = EditNoteCommand(investigationId = investigationId, userId = userId, noteId = noteId, text = request.text)
}
