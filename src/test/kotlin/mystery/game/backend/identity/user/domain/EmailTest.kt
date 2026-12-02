package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.EmailMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EmailTest {
    @Test
    fun `an email is trimmed and lowercased`() {
        assertEquals("ada@example.com", EmailMother.of("  Ada@Example.COM ").value)
    }

    @Test
    fun `an email of the maximum length is accepted`() {
        val raw = "a".repeat(Email.MAX_LENGTH - "@example.com".length) + "@example.com"

        assertEquals(Email.MAX_LENGTH, EmailMother.of(raw).value.length)
    }

    @Test
    fun `an email that is malformed or too long is rejected`() {
        val tooLong = "a".repeat(Email.MAX_LENGTH - "@example.com".length + 1) + "@example.com"
        listOf("", "   ", "plain", "@example.com", "ada@", "ada@example", "a b@example.com", "a@@example.com", tooLong).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") {
                Email.createOrElse(raw) { IllegalArgumentException("Invalid email") }
            }
        }
    }

    @Test
    fun `a random email is valid`() {
        assertEquals(true, EmailMother.random().value.contains("@"))
    }
}
