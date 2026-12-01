package mystery.game.backend.investigation.investigation.infrastructure.generator

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SecureRandomCodeGeneratorTest {
    private val generator = SecureRandomCodeGenerator()

    @Test
    fun `every generated code has eight digits`() {
        repeat(SAMPLES) {
            val code = generator.displayCode().value

            assertEquals(8, code.length)
            assertTrue(code.all { it in '0'..'9' }, "not only digits: $code")
        }
    }

    @Test
    fun `codes are not all the same`() {
        val codes = List(SAMPLES) { generator.displayCode().value }.toSet()

        assertTrue(codes.size > 1)
    }

    @Test
    fun `leading zeros are kept`() {
        val withLeadingZero = generateSequence { generator.displayCode().value }.take(LEADING_ZERO_SAMPLES).any { it.startsWith("0") }

        assertTrue(withLeadingZero)
    }

    private companion object {
        const val SAMPLES = 2_000
        const val LEADING_ZERO_SAMPLES = 2_000
    }
}
