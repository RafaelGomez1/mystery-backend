package mystery.game.backend.investigation.board.infrastructure.rest.search

import mystery.game.backend.infrastructure.api.SearchBoardNotesApi
import mystery.game.backend.infrastructure.contract.BoardNotesResponse
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchBoardNotesController(
    private val handler: SearchBoardNotesQueryHandler,
) : SearchBoardNotesApi {
    private val mapper = SearchBoardNotesApiMapper()

    override suspend fun searchBoardNotes(
        investigationId: String,
        seat: String,
    ): BoardNotesResponse {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        return mapper.toResponse(handler.handle(mapper.toQuery(participant.investigationId)))
    }
}
