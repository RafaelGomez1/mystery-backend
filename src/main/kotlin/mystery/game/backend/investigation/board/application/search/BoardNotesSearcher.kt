package mystery.game.backend.investigation.board.application.search

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria.ByInvestigation
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.shared.id.InvestigationId

class BoardNotesSearcher(private val repository: BoardRepository) {
    suspend operator fun invoke(investigationId: InvestigationId): Board =
        repository.find(ByInvestigation(investigationId)) ?: throw BoardNotFound(investigationId)
}
