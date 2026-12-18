package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.mother.IntroOutlineMother

import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CaseOutlineTest {
    private val invalid = IllegalArgumentException("invalid")

    @Test
    fun `an outline without stages is rejected`() {
        assertFailsWith<IllegalArgumentException> { CaseOutline.createOrElse(IntroOutlineMother.random(), emptyList()) { invalid } }
    }

    @Test
    fun `the first stage is the one with the lowest number whatever the list order`() {
        val first = StageOutlineMother.random(number = StageNumberMother.of(1))
        val outline =
            CaseOutlineMother.random(
                listOf(StageOutlineMother.random(number = StageNumberMother.of(3)), first, StageOutlineMother.random(number = StageNumberMother.of(2))),
            )

        assertEquals(first, outline.firstStage())
    }

    @Test
    fun `a stage is found by id with its hints and an unknown stage is not`() {
        val hints = StageHintsMother.consecutive(2)
        val stage = StageOutlineMother.random(number = StageNumberMother.of(2), hints = hints)
        val outline = CaseOutlineMother.random(listOf(StageOutlineMother.random(number = StageNumberMother.of(1)), stage))

        assertEquals(stage, outline.stage(stage.id))
        assertEquals(hints, outline.stage(stage.id)?.hints)
        assertNull(outline.stage(StageIdMother.of("unknown-stage")))
    }

    @Test
    fun `the stage after a middle stage is the next numbered one`() {
        val first = StageIdMother.of("stage-1")
        val second = StageIdMother.of("stage-2")
        val third = StageIdMother.of("stage-3")
        val outline = CaseOutlineMother.ofStageIds(listOf(first, second, third))

        assertEquals(second, outline.requireStageAfter(CaseIdMother.random(), first).id)
        assertEquals(third, outline.requireStageAfter(CaseIdMother.random(), second).id)
    }

    @Test
    fun `the stage after a stage is the one numbered next even when the list order differs`() {
        val first = StageOutlineMother.random(number = StageNumberMother.of(1))
        val second = StageOutlineMother.random(number = StageNumberMother.of(2))
        val third = StageOutlineMother.random(number = StageNumberMother.of(3))
        val outline = CaseOutlineMother.random(listOf(third, first, second))

        assertEquals(second, outline.requireStageAfter(CaseIdMother.random(), first.id))
        assertEquals(third, outline.requireStageAfter(CaseIdMother.random(), second.id))
    }

    @Test
    fun `the stage with the highest number has no next stage even when it is not last in the list`() {
        val first = StageOutlineMother.random(number = StageNumberMother.of(1))
        val last = StageOutlineMother.random(number = StageNumberMother.of(2))
        val outline = CaseOutlineMother.random(listOf(last, first))

        assertFailsWith<NoNextStage> { outline.requireStageAfter(CaseIdMother.random(), last.id) }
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
