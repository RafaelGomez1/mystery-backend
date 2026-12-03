package mystery.game.backend.investigation.board.domain

import mystery.game.backend.investigation.board.mother.NoteTextMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BoardValueObjectsTest {
    private val invalid = { IllegalArgumentException() }

    @Test
    fun `a blank note text is rejected`() {
        assertFailsWith<IllegalArgumentException> { NoteText.createOrElse("   ", invalid) }
        assertFailsWith<IllegalArgumentException> { NoteText.createOrElse("", invalid) }
    }

    @Test
    fun `a note text longer than 500 characters is rejected`() {
        assertFailsWith<IllegalArgumentException> { NoteText.createOrElse("a".repeat(501), invalid) }
    }

    @Test
    fun `a note text of exactly 500 characters is accepted`() {
        assertEquals("a".repeat(500), NoteTextMother.of("a".repeat(500)).value)
    }

    @Test
    fun `a note id that is not a uuid is rejected`() {
        assertFailsWith<IllegalArgumentException> { NoteId.createOrElse("not-a-uuid", invalid) }
    }

    @Test
    fun `a blank character id is rejected`() {
        assertFailsWith<IllegalArgumentException> { CharacterId.createOrElse(" ", invalid) }
    }

    @Test
    fun `a blank character name is rejected`() {
        assertFailsWith<IllegalArgumentException> { CharacterName.createOrElse(" ", invalid) }
    }
}
