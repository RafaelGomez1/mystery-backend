package mystery.game.backend.investigation.board.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria
import mystery.game.backend.shared.fakes.FakeRepository
import mystery.game.backend.shared.id.InvestigationId

class FakeBoardRepository :
    BoardRepository,
    FakeRepository<InvestigationId, Board> {
    override val elements = mutableMapOf<InvestigationId, Board>()
    override val errors = mutableListOf<Throwable>()

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(board: Board) {
        willFailWith { elements.saveOrUpdate(board, board.investigationId) }
    }

    override suspend fun find(criteria: FindBoardCriteria): Board? =
        willFailWith {
            when (criteria) {
                is FindBoardCriteria.ByInvestigation -> elements[criteria.investigationId]
            }
        }
}
