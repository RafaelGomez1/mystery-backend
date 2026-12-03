package mystery.game.backend.investigation.board.infrastructure.database

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria

class MongoBoardRepository(
    private val repository: JpaBoardRepository,
) : BoardRepository {
    override suspend fun save(board: Board) {
        repository.save(board.toDocument())
    }

    override suspend fun find(criteria: FindBoardCriteria): Board? =
        when (criteria) {
            is FindBoardCriteria.ByInvestigation -> repository.findById(criteria.investigationId.value.toString())
        }?.toDomain()
}
