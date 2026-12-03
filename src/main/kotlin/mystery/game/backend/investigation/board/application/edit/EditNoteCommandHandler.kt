package mystery.game.backend.investigation.board.application.edit

import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class EditNoteCommandHandler(
    boards: BoardRepository,
    investigations: InvestigationRepository,
    recordEvents: RecordInvestigationEventsCommandHandler,
    transactions: TransactionRunner,
) {
    private val editor = NoteEditor(boards, investigations, recordEvents, transactions)

    suspend fun handle(command: EditNoteCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        val noteId = NoteId.createOrElse(command.noteId) { InvalidNoteId(command.noteId) }
        val text = NoteText.createOrElse(command.text) { InvalidNoteText(command.text.length) }
        editor(investigationId, userId, noteId, text)
    }
}
