package mystery.game.backend.investigation.board.application.add

import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.CharacterId
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class AddNoteCommandHandler(
    boards: BoardRepository,
    investigations: InvestigationRepository,
    caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
) {
    private val adder = NoteAdder(boards, investigations, caseRules, recordEvents, clock, transactions)

    suspend fun handle(command: AddNoteCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        val noteId = NoteId.createOrElse(command.noteId) { InvalidNoteId(command.noteId) }
        val text = NoteText.createOrElse(command.text) { InvalidNoteText(command.text.length) }
        val character = command.characterId?.let { raw -> CharacterId.createOrElse(raw) { InvalidCharacterId(raw) } }
        adder(investigationId, userId, noteId, text, character)
    }
}
