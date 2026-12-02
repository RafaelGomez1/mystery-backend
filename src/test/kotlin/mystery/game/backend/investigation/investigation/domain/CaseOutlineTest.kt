package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CaseOutlineTest {
    private val invalid = IllegalArgumentException("invalid")

    @Test
    fun `an outline without stages is rejected`() {
        assertFailsWith<IllegalArgumentException> { CaseOutline.createOrElse(emptyList()) { invalid } }
    }

    @Test
    fun `the first stage is the first of the list`() {
        val first = StageOutlineMother.random()
        val outline = CaseOutlineMother.random(listOf(first, StageOutlineMother.random()))

        assertEquals(first.id, outline.firstStage())
    }

    @Test
    fun `a stage is found by id with its hints and an unknown stage is not`() {
        val hints = listOf(HintIdMother.random(), HintIdMother.random())
        val stage = StageOutlineMother.random(hints = hints)
        val outline = CaseOutlineMother.random(listOf(StageOutlineMother.random(), stage))

        assertEquals(stage, outline.stage(stage.id))
        assertEquals(hints, outline.stage(stage.id)?.hints)
        assertNull(outline.stage(StageIdMother.of("unknown-stage")))
    }
}
