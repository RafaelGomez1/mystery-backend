package mystery.game.backend.investigation.members.infrastructure.generator

import org.junit.jupiter.api.Test
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SecureRandomMemberTokenGeneratorTest {
    private val generator = SecureRandomMemberTokenGenerator()

    @Test
    fun `every token is 32 random bytes in unpadded base64url`() {
        repeat(SAMPLES) {
            val value = generator.generate().value

            assertEquals(43, value.length, "unexpected length: ${value.length}")
            assertTrue(value.all { it.isLetterOrDigit() && it.code < 128 || it == '-' || it == '_' }, "unexpected character in a token")
            assertEquals(32, Base64.getUrlDecoder().decode(value).size)
        }
    }

    @Test
    fun `tokens never repeat`() {
        val tokens = List(SAMPLES) { generator.generate().value }.toSet()

        assertEquals(SAMPLES, tokens.size)
    }

    @Test
    fun `a token hashes to a valid and different value`() {
        val token = generator.generate()

        assertEquals(token.hash(), token.hash())
        assertTrue(token.hash().value != token.value)
    }

    private companion object {
        const val SAMPLES = 2_000
    }
}
