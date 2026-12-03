package mystery.game.backend.shared.id

import mystery.game.backend.shared.mother.StageNumberMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StageNumberTest {
    @Test
    fun `a stage number accepts one and above`() {
        assertEquals(1, StageNumberMother.of(1).value)
        assertEquals(7, StageNumberMother.of(7).value)
    }

    @Test
    fun `a stage number rejects zero and negatives`() {
        listOf(0, -1, -10).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=$raw") {
                StageNumber.createOrElse(raw) { IllegalArgumentException("Invalid stage number: $raw") }
            }
        }
    }

    @Test
    fun `the next stage number is one above`() {
        assertEquals(StageNumberMother.of(3), StageNumberMother.of(2).next())
    }

    @Test
    fun `stage numbers compare by value`() {
        assertTrue(StageNumberMother.of(1) < StageNumberMother.of(2))
        assertEquals(listOf(1, 2, 3), listOf(StageNumberMother.of(3), StageNumberMother.of(1), StageNumberMother.of(2)).sorted().map { it.value })
    }
}
