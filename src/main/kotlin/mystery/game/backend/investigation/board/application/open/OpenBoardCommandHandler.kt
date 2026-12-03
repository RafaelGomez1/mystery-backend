package mystery.game.backend.investigation.board.application.open

import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class OpenBoardCommandHandler(repository: BoardRepository) {
    private val opener = BoardOpener(repository)

    suspend fun handle(command: OpenBoardCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        opener(investigationId)
    }
}
