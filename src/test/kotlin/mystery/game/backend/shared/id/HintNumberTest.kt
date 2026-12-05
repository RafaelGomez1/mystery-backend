package mystery.game.backend.shared.id

import mystery.game.backend.shared.mother.HintNumberMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HintNumberTest {
    @Test
    fun `a hint number accepts one and above`() {
        assertEquals(1, HintNumberMother.of(1).value)
        assertEquals(7, HintNumberMother.of(7).value)
    }

    @Test
    fun `a hint number rejects zero and negatives`() {
        listOf(0, -1, -10).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=$raw") {
                HintNumber.createOrElse(raw) { IllegalArgumentException("Invalid hint number: $raw") }
            }
        }
    }

    @Test
    fun `hint numbers compare by value`() {
        assertTrue(HintNumberMother.of(1) < HintNumberMother.of(2))
        assertEquals(listOf(1, 2, 3), listOf(HintNumberMother.of(3), HintNumberMother.of(1), HintNumberMother.of(2)).sorted().map { it.value })
    }
}
