package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.SurnameMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SurnameTest {
    @Test
    fun `a surname is trimmed`() {
        assertEquals("Lovelace", SurnameMother.of("  Lovelace ").value)
    }

    @Test
    fun `a surname of the maximum length is accepted`() {
        val raw = "a".repeat(Surname.MAX_LENGTH)

        assertEquals(raw, SurnameMother.of(raw).value)
    }

    @Test
    fun `a blank or too long surname is rejected`() {
        listOf("", "   ", "a".repeat(Surname.MAX_LENGTH + 1)).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") {
                Surname.createOrElse(raw) { IllegalArgumentException("Invalid surname") }
            }
        }
    }

    @Test
    fun `a random surname is valid`() {
        assertEquals(false, SurnameMother.random().value.isBlank())
    }
}
