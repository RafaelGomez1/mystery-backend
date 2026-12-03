package mystery.game.backend.investigation.board.domain

import mystery.game.backend.shared.id.InvestigationId

interface BoardRepository {
    suspend fun save(board: Board)

    suspend fun find(criteria: FindBoardCriteria): Board?
}

sealed interface FindBoardCriteria {
    data class ByInvestigation(val investigationId: InvestigationId) : FindBoardCriteria
}
