package mystery.game.backend.investigation.board.infrastructure.rest.edit

import mystery.game.backend.infrastructure.api.EditBoardNoteApi
import mystery.game.backend.infrastructure.contract.EditBoardNoteRequest
import mystery.game.backend.investigation.board.application.edit.EditNoteCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class EditBoardNoteController(
    private val handler: EditNoteCommandHandler,
) : EditBoardNoteApi {
    private val mapper = EditBoardNoteApiMapper()

    override suspend fun editBoardNote(
        investigationId: String,
        noteId: String,
        editBoardNoteRequest: EditBoardNoteRequest,
    ) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId(), noteId, editBoardNoteRequest))
    }
}
