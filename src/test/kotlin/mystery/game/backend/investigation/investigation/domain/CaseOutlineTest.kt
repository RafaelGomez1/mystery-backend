package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.mother.CaseIdMother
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

    @Test
    fun `the stage after a middle stage is the next one of the list`() {
        val first = StageIdMother.of("stage-1")
        val second = StageIdMother.of("stage-2")
        val third = StageIdMother.of("stage-3")
        val outline = CaseOutlineMother.ofStageIds(listOf(first, second, third))

        assertEquals(second, outline.requireStageAfter(CaseIdMother.random(), first))
        assertEquals(third, outline.requireStageAfter(CaseIdMother.random(), second))
    }

    @Test
    fun `the last stage has no next stage`() {
        val first = StageIdMother.of("stage-1")
        val last = StageIdMother.of("stage-2")
        val outline = CaseOutlineMother.ofStageIds(listOf(first, last))

        assertFailsWith<NoNextStage> { outline.requireStageAfter(CaseIdMother.random(), last) }
    }

    @Test
    fun `asking for the stage after an unknown stage is rejected as stage not found`() {
        val outline = CaseOutlineMother.ofStageIds(listOf(StageIdMother.of("stage-1"), StageIdMother.of("stage-2")))

        assertFailsWith<StageNotFound> { outline.requireStageAfter(CaseIdMother.random(), StageIdMother.of("unknown-stage")) }
    }
}
