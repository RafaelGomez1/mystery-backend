package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.GivenNameMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GivenNameTest {
    @Test
    fun `a given name is trimmed`() {
        assertEquals("Ada", GivenNameMother.of("  Ada ").value)
    }

    @Test
    fun `a given name of the maximum length is accepted`() {
        val raw = "a".repeat(GivenName.MAX_LENGTH)

        assertEquals(raw, GivenNameMother.of(raw).value)
    }

    @Test
    fun `a blank or too long given name is rejected`() {
        listOf("", "   ", "a".repeat(GivenName.MAX_LENGTH + 1)).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") {
                GivenName.createOrElse(raw) { IllegalArgumentException("Invalid given name") }
            }
        }
    }

    @Test
    fun `a random given name is valid`() {
        assertEquals(false, GivenNameMother.random().value.isBlank())
    }
}
