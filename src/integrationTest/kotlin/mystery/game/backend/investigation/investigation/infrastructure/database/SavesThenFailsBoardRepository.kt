package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria
import mystery.game.backend.shared.id.InvestigationId

class SavesThenFailsBoardRepository(
    private val delegate: BoardRepository,
) : BoardRepository {
    var attemptedFor: InvestigationId? = null
        private set

    override suspend fun save(board: Board) {
        attemptedFor = board.investigationId
        delegate.save(board)
        throw IllegalStateException("The board was written and then the write failed")
    }

    override suspend fun find(criteria: FindBoardCriteria): Board? = delegate.find(criteria)
}
