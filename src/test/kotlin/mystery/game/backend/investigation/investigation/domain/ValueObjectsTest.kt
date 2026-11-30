package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationIdMother
import mystery.game.backend.investigation.investigation.mother.StageIdMother
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Pure value-object parsing tests.
class ValueObjectsTest {
    private val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
    private val notCanonicalUuids = listOf("", "   ", "not-a-uuid", "1-1-1-1-1", "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a1")

    @Test
    fun `an investigation id accepts a canonical uuid, trims it and lowercases it`() {
        assertEquals(UUID.fromString(uuid), InvestigationIdMother.of(uuid).value)
        assertEquals(UUID.fromString(uuid), InvestigationIdMother.of("  $uuid  ").value)
        assertEquals(UUID.fromString(uuid), InvestigationIdMother.of(uuid.uppercase()).value)
    }

    @Test
    fun `an investigation id rejects anything that is not a canonical uuid`() {
        notCanonicalUuids.forEach { raw ->
            assertFailsWith<InvalidInvestigationId>("raw=[$raw]") {
                InvestigationId.createOrElse(raw) { InvalidInvestigationId(raw) }
            }
        }
    }

    @Test
    fun `a case id accepts a canonical uuid, trims it and lowercases it`() {
        assertEquals(UUID.fromString(uuid), CaseIdMother.of(uuid).value)
        assertEquals(UUID.fromString(uuid), CaseIdMother.of("  $uuid  ").value)
        assertEquals(UUID.fromString(uuid), CaseIdMother.of(uuid.uppercase()).value)
    }

    @Test
    fun `a case id rejects anything that is not a canonical uuid`() {
        notCanonicalUuids.forEach { raw ->
            assertFailsWith<InvalidCaseId>("raw=[$raw]") { CaseId.createOrElse(raw) { InvalidCaseId(raw) } }
        }
    }

    @Test
    fun `random ids are valid and distinct`() {
        assertEquals(false, InvestigationIdMother.random() == InvestigationIdMother.random())
        assertEquals(false, CaseIdMother.random() == CaseIdMother.random())
    }

    @Test
    fun `a stage id accepts an opaque token and trims it`() {
        assertEquals("stage-1", StageIdMother.of("stage-1").value)
        assertEquals("stage-1", StageIdMother.of("  stage-1  ").value)
    }

    @Test
    fun `a stage id accepts up to 64 characters`() {
        val raw = "a".repeat(64)

        assertEquals(raw, StageIdMother.of(raw).value)
    }

    @Test
    fun `a stage id rejects empty, blank, too long or whitespace-containing values`() {
        listOf("", "   ", "a".repeat(65), "two words", "tab\tinside", "new\nline").forEach { raw ->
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
}
