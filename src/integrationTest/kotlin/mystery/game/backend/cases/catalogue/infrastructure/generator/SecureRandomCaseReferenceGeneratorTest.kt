package mystery.game.backend.cases.catalogue.infrastructure.generator

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SecureRandomCaseReferenceGeneratorTest {
    private val generator = SecureRandomCaseReferenceGenerator()

    @Test
    fun `every generated reference has 8 characters among A to Z and 0 to 9`() {
        val references = List(GENERATIONS) { generator.generate().value }

        references.forEach { assertTrue(FORMAT.matches(it), "unexpected reference $it") }
    }

    @Test
    fun `generated references are not all the same`() {
        val references = List(GENERATIONS) { generator.generate().value }

        assertTrue(references.toSet().size > 1)
    }

    @Test
    fun `the whole alphabet is used across many generations`() {
        val used = List(GENERATIONS) { generator.generate().value }.flatMap { it.toList() }.toSet()

        assertEquals(36, used.size)
    }

    private companion object {
        const val GENERATIONS = 2_000
        val FORMAT = Regex("[A-Z0-9]{8}")
    }
}
