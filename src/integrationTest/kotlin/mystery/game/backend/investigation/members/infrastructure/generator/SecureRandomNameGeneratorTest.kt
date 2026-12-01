package mystery.game.backend.investigation.members.infrastructure.generator

import mystery.game.backend.investigation.members.domain.DetectiveName
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SecureRandomNameGeneratorTest {
    private val generator = SecureRandomNameGenerator()

    @Test
    fun `every generated name is a valid detective name of an adjective and an animal`() {
        repeat(SAMPLES) {
            val name = generator.detectiveName().value

            assertTrue(name.length <= DetectiveName.MAX_LENGTH, "too long: $name")
            assertEquals(2, name.split(' ').size, "not two words: $name")
            assertTrue(name.split(' ').all { it.isNotBlank() && it.first().isUpperCase() }, "not capitalized: $name")
        }
    }

    @Test
    fun `names are not all the same`() {
        val names = List(SAMPLES) { generator.detectiveName().value }.toSet()

        assertTrue(names.size > 1)
    }

    private companion object {
        const val SAMPLES = 2_000
    }
}
