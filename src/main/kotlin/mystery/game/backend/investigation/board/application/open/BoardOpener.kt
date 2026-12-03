package mystery.game.backend.investigation.board.application.open

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.shared.id.InvestigationId

class BoardOpener(private val repository: BoardRepository) {
    suspend operator fun invoke(investigationId: InvestigationId) {
        repository.save(Board.open(investigationId))
    }
}
