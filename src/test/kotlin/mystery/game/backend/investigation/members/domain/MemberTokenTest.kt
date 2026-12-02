package mystery.game.backend.investigation.members.domain

import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenHashMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MemberTokenTest {
    @Test
    fun `a member token rejects blank values`() {
        listOf("", "   ", "\t\n").forEach { raw ->
            assertFailsWith<IllegalStateException>("raw=[$raw]") { MemberToken.createOrElse(raw) { IllegalStateException("invalid") } }
        }
    }

    @Test
    fun `a member token hashes to the sha-256 hex of its utf-8 bytes`() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", MemberTokenMother.of("abc").hash().value)
    }

    @Test
    fun `hashing is deterministic and different tokens have different hashes`() {
        val token = MemberTokenMother.random()

        assertEquals(token.hash(), MemberTokenMother.of(token.value).hash())
        assertNotEquals(MemberTokenMother.of("one").hash(), MemberTokenMother.of("two").hash())
    }

    @Test
    fun `a member token does not reveal its value when printed`() {
        val token = MemberTokenMother.of("lead-token-value")

        assertFalse(token.toString().contains("lead-token-value"))
    }

    @Test
    fun `a member token hash accepts 64 lowercase hex characters`() {
        val raw = "a".repeat(64)

        assertEquals(raw, MemberTokenHashMother.of(raw).value)
        assertEquals(64, MemberTokenHashMother.random().value.length)
    }

    @Test
    fun `a member token hash rejects uppercase, short, long and non hex values`() {
        listOf("A".repeat(64), "a".repeat(63), "a".repeat(65), "g".repeat(64), "").forEach { raw ->
            assertFailsWith<IllegalStateException>("raw=[$raw]") { MemberTokenHash.createOrElse(raw) { IllegalStateException("invalid") } }
        }
    }

    @Test
    fun `only a lead of the same investigation is lead of it`() {
        val investigationId = InvestigationIdMother.random()

        assertTrue(MemberMother.lead(investigationId = investigationId).isLeadOf(investigationId))
        assertFalse(MemberMother.lead().isLeadOf(investigationId))
        assertFalse(MemberMother.display(investigationId = investigationId).isLeadOf(investigationId))
        assertFalse(MemberMother.detective(investigationId = investigationId).isLeadOf(investigationId))
    }
}
