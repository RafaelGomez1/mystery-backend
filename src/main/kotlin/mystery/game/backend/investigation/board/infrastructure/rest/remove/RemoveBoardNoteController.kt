package mystery.game.backend.investigation.board.infrastructure.rest.remove

import mystery.game.backend.infrastructure.api.RemoveBoardNoteApi
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RemoveBoardNoteController(
    private val handler: RemoveNoteCommandHandler,
) : RemoveBoardNoteApi {
    private val mapper = RemoveBoardNoteApiMapper()

    override suspend fun removeBoardNote(
        investigationId: String,
        noteId: String,
    ) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId(), noteId))
    }
}
