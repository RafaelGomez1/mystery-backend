package mystery.game.backend.shared.id

import mystery.game.backend.shared.mother.HintIdMother
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HintIdTest {
    private val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"

    @Test
    fun `a hint id accepts a uuid`() {
        assertEquals(UUID.fromString(uuid), HintIdMother.of(uuid).value)
    }

    @Test
    fun `a hint id rejects anything that is not a uuid`() {
        listOf("", "   ", "not-a-uuid").forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") {
                HintId.createOrElse(raw) { IllegalArgumentException("Invalid hint id: $raw") }
            }
        }
    }

    @Test
    fun `a hint id built from a uuid keeps it`() {
        val raw = UUID.randomUUID()

        assertEquals(raw, HintId.from(raw).value)
    }
}
