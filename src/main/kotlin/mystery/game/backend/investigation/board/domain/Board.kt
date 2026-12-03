package mystery.game.backend.investigation.board.domain

import mystery.game.backend.investigation.board.domain.exception.BoardFull
import mystery.game.backend.investigation.board.domain.exception.NoteNotFound
import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

@ConsistentCopyVisibility
data class Board private constructor(
    val investigationId: InvestigationId,
    val notes: List<BoardNote>,
) {
    fun addNote(
        id: NoteId,
        content: NoteContent,
        at: OffsetDateTime,
    ): Board {
        if (notes.any { it.id == id }) return this
        if (notes.size >= MAX_NOTES) throw BoardFull(investigationId, MAX_NOTES)
        return copy(notes = notes + BoardNote.write(id, content, at))
    }

    fun editNote(
        id: NoteId,
        text: NoteText,
    ): Board {
        val note = notes.firstOrNull { it.id == id } ?: throw NoteNotFound(investigationId, id)
        val edited = note.withText(text)
        return if (edited == note) this else copy(notes = notes.map { if (it.id == id) edited else it })
    }

    fun removeNote(id: NoteId): Board = if (notes.none { it.id == id }) this else copy(notes = notes.filterNot { it.id == id })

    companion object {
        const val MAX_NOTES = 50

        fun open(investigationId: InvestigationId): Board = Board(investigationId, emptyList())

        fun restore(
            investigationId: InvestigationId,
            notes: List<BoardNote>,
        ): Board = Board(investigationId, notes)
    }
}
