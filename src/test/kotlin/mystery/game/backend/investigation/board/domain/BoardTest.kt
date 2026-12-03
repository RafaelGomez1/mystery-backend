package mystery.game.backend.investigation.board.domain

import mystery.game.backend.investigation.board.domain.exception.BoardFull
import mystery.game.backend.investigation.board.domain.exception.NoteNotFound
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.CharacterNameMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.board.mother.NoteTextMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class BoardTest {
    private val at = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @Test
    fun `added notes are appended in order`() {
        val first = NoteIdMother.random()
        val second = NoteIdMother.random()
        val firstContent = NoteContentMother.general()
        val secondContent = NoteContentMother.character()

        val board = BoardMother.open().addNote(first, firstContent, at).addNote(second, secondContent, at)

        assertEquals(listOf(first, second), board.notes.map { it.id })
        assertEquals(listOf(firstContent, secondContent), board.notes.map { it.content })
    }

    @Test
    fun `a note is written at its instant in UTC truncated to milliseconds`() {
        val local = OffsetDateTime.parse("2026-03-01T12:00:00.123456789+02:00")

        val board = BoardMother.open().addNote(NoteIdMother.random(), NoteContentMother.general(), local)

        val writtenAt = board.notes.single().writtenAt
        assertEquals(OffsetDateTime.parse("2026-03-01T10:00:00.123Z"), writtenAt)
        assertEquals(ZoneOffset.UTC, writtenAt.offset)
    }

    @Test
    fun `adding a note with an existing id is a no-op that returns the same board`() {
        val id = NoteIdMother.random()
        val board = BoardMother.open().addNote(id, NoteContentMother.general(), at)

        val again = board.addNote(id, NoteContentMother.general(), at.plusHours(1))

        assertSame(board, again)
    }

    @Test
    fun `adding to a full board fails with board full`() {
        val board = BoardMother.withNotes(Board.MAX_NOTES)

        assertFailsWith<BoardFull> { board.addNote(NoteIdMother.random(), NoteContentMother.general(), at) }
    }

    @Test
    fun `the last allowed note is accepted`() {
        val board = BoardMother.withNotes(Board.MAX_NOTES - 1)

        val full = board.addNote(NoteIdMother.random(), NoteContentMother.general(), at)

        assertEquals(Board.MAX_NOTES, full.notes.size)
    }

    @Test
    fun `re-adding an existing id on a full board is still a no-op`() {
        val board = BoardMother.withNotes(Board.MAX_NOTES)

        assertSame(board, board.addNote(board.notes.first().id, NoteContentMother.general(), at))
    }

    @Test
    fun `several character notes for the same character are allowed`() {
        val character = CharacterIdMother.random()
        val name = CharacterNameMother.random()

        val board =
            BoardMother.open()
                .addNote(NoteIdMother.random(), NoteContentMother.character(character, name), at)
                .addNote(NoteIdMother.random(), NoteContentMother.character(character, name), at)

        assertEquals(2, board.notes.size)
    }

    @Test
    fun `editing a character note changes only its text`() {
        val character = CharacterIdMother.random()
        val name = CharacterNameMother.random()
        val id = NoteIdMother.random()
        val other = NoteIdMother.random()
        val otherContent = NoteContentMother.general()
        val newText = NoteTextMother.of("new text")
        val board =
            BoardMother.open()
                .addNote(id, NoteContentMother.character(character, name, NoteTextMother.of("old text")), at)
                .addNote(other, otherContent, at)

        val edited = board.editNote(id, newText)

        assertEquals(NoteContent.Character(character, name, newText), edited.notes.first { it.id == id }.content)
        assertEquals(board.notes.first { it.id == id }.writtenAt, edited.notes.first { it.id == id }.writtenAt)
        assertEquals(otherContent, edited.notes.first { it.id == other }.content)
        assertEquals(listOf(id, other), edited.notes.map { it.id })
    }

    @Test
    fun `editing a general note keeps it general`() {
        val id = NoteIdMother.random()
        val newText = NoteTextMother.of("new text")
        val board = BoardMother.open().addNote(id, NoteContentMother.general(NoteTextMother.of("old text")), at)

        val edited = board.editNote(id, newText)

        assertEquals(NoteContent.General(newText), edited.notes.single().content)
    }

    @Test
    fun `an identical edit returns the same board`() {
        val id = NoteIdMother.random()
        val text = NoteTextMother.of("same text")
        val board = BoardMother.open().addNote(id, NoteContentMother.character(text = text), at)

        assertSame(board, board.editNote(id, text))
    }

    @Test
    fun `editing an unknown note fails with note not found`() {
        assertFailsWith<NoteNotFound> { BoardMother.withNotes(2).editNote(NoteIdMother.random(), NoteTextMother.random()) }
    }

    @Test
    fun `removing a note removes only that one`() {
        val keep = NoteIdMother.random()
        val drop = NoteIdMother.random()
        val board = BoardMother.open().addNote(keep, NoteContentMother.general(), at).addNote(drop, NoteContentMother.general(), at)

        val removed = board.removeNote(drop)

        assertEquals(listOf(keep), removed.notes.map { it.id })
    }

    @Test
    fun `removing an unknown note returns the same board`() {
        val board = BoardMother.withNotes(2, InvestigationIdMother.random())

        assertSame(board, board.removeNote(NoteIdMother.random()))
    }

    @Test
    fun `a removed note id can be added again`() {
        val id = NoteIdMother.random()
        val board = BoardMother.open().addNote(id, NoteContentMother.general(), at).removeNote(id)

        assertEquals(listOf(id), board.addNote(id, NoteContentMother.general(), at).notes.map { it.id })
    }
}
