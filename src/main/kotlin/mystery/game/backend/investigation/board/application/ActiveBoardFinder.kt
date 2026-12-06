package mystery.game.backend.investigation.board.application

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria.ByInvestigation
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

data class ActiveBoard(
    val board: Board,
    val caseId: CaseId,
)

class ActiveBoardFinder(
    private val investigations: InvestigationRepository,
    private val boards: BoardRepository,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): ActiveBoard {
        val investigation = investigations.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        if (!investigation.isOngoing()) throw InvestigationNotActive(id)
        val board = boards.find(ByInvestigation(id)) ?: throw BoardNotFound(id)
        return ActiveBoard(board, investigation.caseId)
    }
}
