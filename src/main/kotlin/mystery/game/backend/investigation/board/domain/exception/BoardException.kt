package mystery.game.backend.investigation.board.domain.exception

import mystery.game.backend.investigation.board.domain.CharacterId
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

sealed class BoardException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : BoardException("Invalid investigation id: $investigationId")

class InvalidUserId(userId: String) : BoardException("Invalid user id: $userId")

class InvalidNoteId(noteId: String) : BoardException("Invalid note id: $noteId")

class InvalidNoteText(length: Int) : BoardException("Invalid note text of length $length")

class InvalidCharacterId(characterId: String) : BoardException("Invalid character id: $characterId")

class InvestigationNotFound(investigationId: InvestigationId) :
    BoardException("Investigation ${investigationId.value} not found")

class InvestigationNotActive(investigationId: InvestigationId) :
    BoardException("Investigation ${investigationId.value} is not active")

class BoardNotFound(investigationId: InvestigationId) :
    BoardException("Board of investigation ${investigationId.value} not found")

class NoteNotFound(investigationId: InvestigationId, noteId: NoteId) :
    BoardException("Note ${noteId.value} not found on the board of investigation ${investigationId.value}")

class BoardFull(investigationId: InvestigationId, max: Int) :
    BoardException("Board of investigation ${investigationId.value} already has $max notes")

class CaseNotOwned(caseId: CaseId, userId: UserId) :
    BoardException("Case ${caseId.value} not found for user ${userId.value}")

class CharacterNotInCase(caseId: CaseId, characterId: CharacterId) :
    BoardException("Character ${characterId.value} is not in case ${caseId.value}")
