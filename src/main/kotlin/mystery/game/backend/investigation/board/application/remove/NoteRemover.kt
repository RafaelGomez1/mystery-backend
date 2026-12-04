package mystery.game.backend.investigation.board.application.remove

import mystery.game.backend.investigation.board.application.ActiveBoardFinder
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.events.application.record.RecordNoteRemovedFromBoard
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class NoteRemover(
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
    ) {
        transactions.inTransaction {
            val (board, _) = activeBoards(investigationId, ownerId)
            val remaining = board.removeNote(noteId)
            if (remaining != board) {
                boards.save(remaining)
                recordEvents.handle(listOf(RecordNoteRemovedFromBoard(investigationId.value.toString(), noteId.value.toString())), ownerId.value.toString())
            }
        }
    }
}
