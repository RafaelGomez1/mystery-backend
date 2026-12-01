package mystery.game.backend.shared.id

import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UserIdTest {
    private val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"

    @Test
    fun `a user id accepts a uuid`() {
        assertEquals(UUID.fromString(uuid), UserIdMother.of(uuid).value)
    }

    @Test
    fun `a user id rejects anything that is not a uuid`() {
        listOf("", "   ", "not-a-uuid").forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") {
                UserId.createOrElse(raw) { IllegalArgumentException("Invalid user id: $raw") }
            }
        }
    }

    @Test
    fun `a user id built from a uuid keeps it`() {
        val raw = UUID.randomUUID()

        assertEquals(raw, UserId.from(raw).value)
    }

    @Test
    fun `random user ids are distinct`() {
        assertEquals(false, UserIdMother.random() == UserIdMother.random())
    }
}
