package mystery.game.backend.investigation.board.infrastructure.rest.add

import mystery.game.backend.infrastructure.contract.AddBoardNoteRequest
import mystery.game.backend.investigation.board.application.add.AddNoteCommand

class AddBoardNoteApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
        request: AddBoardNoteRequest,
    ): AddNoteCommand =
        AddNoteCommand(
            investigationId = investigationId,
            userId = userId,
            noteId = request.noteId,
            text = request.text,
            characterId = request.characterId,
        )
}
