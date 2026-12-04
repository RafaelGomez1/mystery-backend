package mystery.game.backend.investigation.board.application.edit

import mystery.game.backend.investigation.board.application.ActiveBoardFinder
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.investigation.events.application.record.RecordNoteEditedOnBoard
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class NoteEditor(
    private val boards: BoardRepository,
    investigations: InvestigationRepository,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val transactions: TransactionRunner,
) {
    private val activeBoards = ActiveBoardFinder(investigations, boards)

    suspend operator fun invoke(
        investigationId: InvestigationId,
        ownerId: UserId,
        noteId: NoteId,
        text: NoteText,
    ) {
        transactions.inTransaction {
            val (board, _) = activeBoards(investigationId, ownerId)
            val edited = board.editNote(noteId, text)
            if (edited != board) {
                boards.save(edited)
                recordEvents.handle(listOf(RecordNoteEditedOnBoard(investigationId.value.toString(), noteId.value.toString())), ownerId.value.toString())
            }
        }
    }
}
