package mystery.game.backend.investigation.board.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.BoardNoteResponse
import mystery.game.backend.infrastructure.contract.BoardNotesResponse
import mystery.game.backend.infrastructure.contract.CharacterBoardNotesResponse
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQuery
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardNote
import mystery.game.backend.investigation.board.domain.NoteContent

class SearchBoardNotesApiMapper {
    fun toQuery(investigationId: String): SearchBoardNotesQuery = SearchBoardNotesQuery(investigationId)

    fun toResponse(board: Board): BoardNotesResponse =
        BoardNotesResponse(
            generalNotes = board.notes.filter { it.content is NoteContent.General }.map { it.toApi() },
            characterNotes =
                board.notes
                    .filter { it.content is NoteContent.Character }
                    .groupBy { (it.content as NoteContent.Character).character }
                    .map { (character, notes) ->
                        CharacterBoardNotesResponse(
                            characterId = character.value,
                            name = (notes.first().content as NoteContent.Character).name.value,
                            notes = notes.map { it.toApi() },
                        )
                    },
        )

    private fun BoardNote.toApi(): BoardNoteResponse = BoardNoteResponse(id = id.value, text = content.text.value)
}
