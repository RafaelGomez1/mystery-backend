package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.AttemptsLeftMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InviteCodeMother
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ValueObjectsTest {
    private val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
    private val invalidUuids = listOf("", "   ", "not-a-uuid")

    @Test
    fun `an investigation id accepts a uuid`() {
        assertEquals(UUID.fromString(uuid), InvestigationIdMother.of(uuid).value)
    }

    @Test
    fun `an investigation id rejects anything that is not a uuid`() {
        invalidUuids.forEach { raw ->
            assertFailsWith<InvalidInvestigationId>("raw=[$raw]") {
                InvestigationId.createOrElse(raw) { InvalidInvestigationId(raw) }
            }
        }
    }

    @Test
    fun `a case id accepts a uuid`() {
        assertEquals(UUID.fromString(uuid), CaseIdMother.of(uuid).value)
    }

    @Test
    fun `a case id rejects anything that is not a uuid`() {
        invalidUuids.forEach { raw ->
            assertFailsWith<InvalidCaseId>("raw=[$raw]") { CaseId.createOrElse(raw) { InvalidCaseId(raw) } }
        }
    }

    @Test
    fun `random ids are valid and distinct`() {
        assertEquals(false, InvestigationIdMother.random() == InvestigationIdMother.random())
        assertEquals(false, CaseIdMother.random() == CaseIdMother.random())
    }

    @Test
    fun `a stage id accepts an opaque token`() {
        assertEquals("stage-1", StageIdMother.of("stage-1").value)
    }

    @Test
    fun `a stage id rejects empty and blank values`() {
        listOf("", "   ").forEach { raw ->
            assertFailsWith<InvalidStageId>("raw=[$raw]") { StageId.createOrElse(raw) { InvalidStageId(raw) } }
        }
    }

    @Test
    fun `a random stage id is valid`() {
        StageIdMother.random()
    }

    @Test
    fun `a hint count accepts zero and positive numbers`() {
        assertEquals(0, HintCountMother.of(0).value)
        assertEquals(7, HintCountMother.of(7).value)
    }

    @Test
    fun `a hint count rejects negative numbers`() {
        assertFailsWith<IllegalArgumentException> {
            HintCount.createOrElse(-1) { IllegalArgumentException("negative") }
        }
    }

    @Test
    fun `zero is a hint count of zero and next adds one`() {
        assertEquals(HintCountMother.of(0), HintCount.zero())
        assertEquals(HintCountMother.of(1), HintCount.zero().next())
        assertEquals(HintCountMother.of(6), HintCountMother.of(5).next())
    }

    @Test
    fun `a random hint count is not negative`() {
        assertEquals(true, HintCountMother.random().value >= 0)
    }

    @Test
    fun `a display code accepts exactly eight digits including leading zeros`() {
        assertEquals("12345678", DisplayCodeMother.of("12345678").value)
        assertEquals("00000042", DisplayCodeMother.of("00000042").value)
    }

    @Test
    fun `a display code rejects anything that is not exactly eight ascii digits`() {
        listOf("", "   ", "1234567", "123456789", "1234567a", "abcdefgh", "1234 678", " 1234567", "1234567 ", "١٢٣٤٥٦٧٨", "1234567٨")
            .forEach { raw ->
                assertFailsWith<InvalidDisplayCode>("raw=[$raw]") {
                    DisplayCode.createOrElse(raw) { InvalidDisplayCode(raw) }
                }
            }
    }

    @Test
    fun `a random display code is valid`() {
        assertEquals(DisplayCode.LENGTH, DisplayCodeMother.random().value.length)
    }

    @Test
    fun `an invite code accepts letters, digits, dot, underscore and dash up to the maximum length`() {
        assertEquals("aZ09._-", InviteCodeMother.of("aZ09._-").value)
        assertEquals(InviteCode.MAX_LENGTH, InviteCodeMother.of("a".repeat(InviteCode.MAX_LENGTH)).value.length)
        assertEquals(true, InviteCodeMother.random().value.isNotEmpty())
    }

    @Test
    fun `an invite code rejects empty, other characters and too long values`() {
        listOf("", " ", "bad code!", "a b", "a/b", "a+b", "a=b", "a\nb", "a".repeat(InviteCode.MAX_LENGTH + 1)).forEach { raw ->
            assertFailsWith<IllegalStateException>("raw=[$raw]") {
                InviteCode.createOrElse(raw) { IllegalStateException("invalid") }
            }
        }
    }

    @Test
    fun `failed accusations accept zero to the maximum and reject anything outside`() {
        (0..FailedAccusations.MAX_ACCUSATION_ATTEMPTS).forEach { assertEquals(it, FailedAccusationsMother.of(it).value) }
        listOf(-1, FailedAccusations.MAX_ACCUSATION_ATTEMPTS + 1).forEach { raw ->
            assertFailsWith<IllegalArgumentException> { FailedAccusations.createOrElse(raw) { IllegalArgumentException("invalid") } }
        }
    }

    @Test
    fun `failed accusations count up to exhaustion and cannot go further`() {
        val afterTwo = FailedAccusationsMother.none().next().next()

        assertFalse(afterTwo.isExhausted())
        assertTrue(afterTwo.next().isExhausted())
        assertFailsWith<IllegalStateException> { FailedAccusationsMother.exhausted().next() }
    }

    @Test
    fun `attempts left is the maximum minus the failed accusations`() {
        assertEquals(listOf(3, 2, 1, 0), (0..3).map { AttemptsLeftMother.after(it).value })
    }
}
