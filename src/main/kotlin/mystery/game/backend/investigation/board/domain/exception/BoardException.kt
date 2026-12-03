package mystery.game.backend.investigation.board.domain.exception

import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.shared.id.InvestigationId

sealed class BoardException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : BoardException("Invalid investigation id: $investigationId")

class BoardFull(investigationId: InvestigationId, max: Int) :
    BoardException("Board of investigation ${investigationId.value} already has $max notes")

class NoteNotFound(investigationId: InvestigationId, noteId: NoteId) :
    BoardException("Note ${noteId.value} not found on the board of investigation ${investigationId.value}")
