package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.DelayMother
import mystery.game.backend.shared.mother.ObjectKeyMother
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.EvidenceName
import mystery.game.backend.shared.casecontent.ObjectKey
import mystery.game.backend.shared.casecontent.Delay

class ValueObjectsTest {
    private class Rejected : RuntimeException()

    @Test
    fun `an object key accepts a relative path`() {
        assertEquals("characters/ada.png", ObjectKeyMother.of("characters/ada.png").value)
    }

    @Test
    fun `an object key rejects blank, absolute, empty-segment and traversal paths`() {
        listOf("", "  ", "/a.png", "a//b.png", "a/", "../a.png", "a/../b.png", "./a.png").forEach { raw ->
            assertFailsWith<Rejected>("raw=[$raw]") { ObjectKey.createOrElse(raw) { Rejected() } }
        }
    }

    @Test
    fun `a delay accepts zero and positive seconds`() {
        assertEquals(Duration.ZERO, DelayMother.of(0).value)
        assertEquals(Duration.ofSeconds(90), DelayMother.of(90).value)
    }

    @Test
    fun `a delay rejects negative seconds`() {
        assertFailsWith<Rejected> { Delay.createOrElse(-1) { Rejected() } }
    }

    @Test
    fun `text and id value objects reject blank values`() {
        listOf("", "   ").forEach { raw ->
            assertFailsWith<Rejected> { CaseTitle.createOrElse(raw) { Rejected() } }
            assertFailsWith<Rejected> { CharacterId.createOrElse(raw) { Rejected() } }
        }
    }

    @Test
    fun `a hint id accepts only uuids`() {
        listOf("", "   ", "h1").forEach { raw -> assertFailsWith<Rejected> { HintId.createOrElse(raw) { Rejected() } } }
        HintId.createOrElse(UUID.randomUUID().toString()) { Rejected() }
    }

    @Test
    fun `an evidence id accepts only uuids`() {
        listOf("", "   ", "e1").forEach { raw -> assertFailsWith<Rejected> { EvidenceId.createOrElse(raw) { Rejected() } } }
        EvidenceId.createOrElse(UUID.randomUUID().toString()) { Rejected() }
    }

    @Test
    fun `an evidence name rejects blank values`() {
        listOf("", "   ").forEach { raw -> assertFailsWith<Rejected> { EvidenceName.createOrElse(raw) { Rejected() } } }
    }

    @Test
    fun `a case reference accepts exactly eight uppercase letters or digits`() {
        listOf("ABCDEFGH", "12345678", "A1B2C3D4", "ZZZZZZZZ").forEach { raw ->
            assertEquals(raw, CaseReferenceMother.of(raw).value)
        }
    }

    @Test
    fun `a case reference rejects other lengths, lowercase, symbols, padding and uuids`() {
        listOf(
            "",
            "        ",
            "ABCDEFG",
            "ABCDEFGHI",
            "abcdefgh",
            "ABCDEFGh",
            "ABCD-FGH",
            "ABCDEFG ",
            " ABCDEFG",
            "ABCDEFGH\n",
            "ÀBCDEFGH",
            UUID.randomUUID().toString(),
        ).forEach { raw ->
            assertFailsWith<Rejected>("raw=[$raw]") { CaseReference.createOrElse(raw) { Rejected() } }
        }
    }
}
