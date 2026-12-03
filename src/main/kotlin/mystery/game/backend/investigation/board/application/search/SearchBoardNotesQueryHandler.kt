package mystery.game.backend.investigation.board.application.search

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class SearchBoardNotesQueryHandler(repository: BoardRepository) {
    private val searcher = BoardNotesSearcher(repository)

    suspend fun handle(query: SearchBoardNotesQuery): Board {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        return searcher(investigationId)
    }
}
