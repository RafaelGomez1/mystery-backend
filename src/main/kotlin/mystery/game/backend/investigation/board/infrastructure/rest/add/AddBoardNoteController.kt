package mystery.game.backend.investigation.board.infrastructure.rest.add

import mystery.game.backend.infrastructure.api.AddBoardNoteApi
import mystery.game.backend.infrastructure.contract.AddBoardNoteRequest
import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class AddBoardNoteController(
    private val handler: AddNoteCommandHandler,
) : AddBoardNoteApi {
    private val mapper = AddBoardNoteApiMapper()

    override suspend fun addBoardNote(
        investigationId: String,
        addBoardNoteRequest: AddBoardNoteRequest,
    ) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId(), addBoardNoteRequest))
    }
}
