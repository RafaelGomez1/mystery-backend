package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StageHintsTest {
    private val invalid = IllegalArgumentException("invalid")

    private fun hint(number: Int) = HintOutlineMother.random(number = HintNumberMother.of(number))

    private fun create(vararg hints: HintOutline) = StageHints.createOrElse(hints.toList()) { invalid }

    @Test
    fun `a stage without hints is valid`() {
        assertEquals(emptyList(), create().hints)
    }

    @Test
    fun `hints numbered one to n are accepted and sorted by number`() {
        val one = hint(1)
        val two = hint(2)
        val three = hint(3)

        assertEquals(listOf(one, two, three), create(three, one, two).hints)
    }

    @Test
    fun `numbers with a gap, not starting at one or duplicated are rejected`() {
        listOf(
            listOf(hint(1), hint(3)),
            listOf(hint(2), hint(3)),
            listOf(hint(1), hint(1)),
            listOf(hint(1), hint(2), hint(2)),
        ).forEach { hints ->
            assertFailsWith<IllegalArgumentException>("numbers=${hints.map { it.number.value }}") {
                StageHints.createOrElse(hints) { invalid }
            }
        }
    }

    @Test
    fun `two hints with the same id are rejected`() {
        val id = HintIdMother.random()
        val first = HintOutlineMother.random(number = HintNumberMother.of(1), id = id)
        val second = HintOutlineMother.random(number = HintNumberMother.of(2), id = id)

        assertFailsWith<IllegalArgumentException> { create(first, second) }
    }

    @Test
    fun `the exception of the caller is the one thrown`() {
        val own = IllegalStateException("mine")

        val thrown = assertFailsWith<IllegalStateException> { StageHints.createOrElse(listOf(hint(2))) { own } }

        assertEquals(own, thrown)
    }

    @Test
    fun `a hint is found by id and an unknown id is not contained`() {
        val hints = StageHintsMother.consecutive(3)
        val second = hints.hints[1]

        assertTrue(second.id in hints)
        assertEquals(second, hints[second.id])
        assertFalse(HintIdMother.random() in hints)
    }

    @Test
    fun `the hint before another is the one with the previous number and the first has none`() {
        val hints = StageHintsMother.consecutive(3)

        assertNull(hints.before(hints.hints[0].id))
        assertEquals(hints.hints[0], hints.before(hints.hints[1].id))
        assertEquals(hints.hints[1], hints.before(hints.hints[2].id))
    }
}
