package mystery.game.backend.investigation.board.application.add

import mystery.game.backend.investigation.board.application.ActiveBoardFinder
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.CharacterId
import mystery.game.backend.investigation.board.domain.CharacterName
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.investigation.board.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.board.domain.exception.CharacterNotInCase
import mystery.game.backend.investigation.events.application.record.RecordNoteAddedToBoard
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class NoteAdder(
    private val boards: BoardRepository,
    investigations: InvestigationRepository,
    private val caseRules: CaseRules,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
) {
    private val activeBoards = ActiveBoardFinder(investigations, boards)

    suspend operator fun invoke(
        investigationId: InvestigationId,
        ownerId: UserId,
        noteId: NoteId,
        text: NoteText,
        character: CharacterId?,
    ) {
        transactions.inTransaction {
            val (board, caseId) = activeBoards(investigationId, ownerId)
            val content = contentOf(caseId, ownerId, text, character)
            val added = board.addNote(noteId, content, clock.now())
            if (added != board) {
                boards.save(added)
                recordEvents.handle(listOf(RecordNoteAddedToBoard(investigationId.value.toString(), noteId.value.toString())), ownerId.value.toString())
            }
        }
    }

    private suspend fun contentOf(
        caseId: CaseId,
        ownerId: UserId,
        text: NoteText,
        character: CharacterId?,
    ): NoteContent {
        if (character == null) return NoteContent.General(text)
        val characters = caseRules.characters(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
        val found = characters.firstOrNull { it.id.value == character.value } ?: throw CharacterNotInCase(caseId, character)
        val name = CharacterName.createOrElse(found.name.value) { IllegalStateException("The case has an invalid character name") }
        return NoteContent.Character(character, name, text)
    }
}
