package mystery.game.backend.investigation.members.domain

import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.investigation.members.mother.DetectiveNameMother
import mystery.game.backend.investigation.members.mother.MemberIdMother
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ValueObjectsTest {
    @Test
    fun `a detective name accepts a non blank value up to the maximum length`() {
        assertEquals("Sherlock", DetectiveNameMother.of("Sherlock").value)
        assertEquals(DetectiveName.MAX_LENGTH, DetectiveNameMother.of("a".repeat(DetectiveName.MAX_LENGTH)).value.length)
        assertEquals(true, DetectiveNameMother.random().value.isNotBlank())
    }

    @Test
    fun `a detective name rejects blank and too long values`() {
        listOf("", "   ", "a".repeat(DetectiveName.MAX_LENGTH + 1)).forEach { raw ->
            assertFailsWith<IllegalStateException>("raw=[$raw]") {
                DetectiveName.createOrElse(raw) { IllegalStateException("invalid") }
            }
        }
    }

    @Test
    fun `a member id accepts a uuid`() {
        val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        assertEquals(UUID.fromString(uuid), MemberIdMother.of(uuid).value)
    }

    @Test
    fun `a member id rejects anything that is not a uuid`() {
        listOf("", "   ", "not-a-uuid").forEach { raw ->
            assertFailsWith<InvalidMemberId>("raw=[$raw]") {
                MemberId.createOrElse(raw) { InvalidMemberId(raw) }
            }
        }
    }
}
