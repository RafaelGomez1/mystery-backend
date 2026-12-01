package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.ProgressVersionMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ValueObjectsTest {
    private val invalid = IllegalArgumentException("invalid")

    @Test
    fun `a sequence number accepts one and above`() {
        assertEquals(1, SequenceNumberMother.of(1).value)
        assertEquals(Long.MAX_VALUE, SequenceNumberMother.of(Long.MAX_VALUE).value)
    }

    @Test
    fun `a sequence number rejects zero and negatives`() {
        listOf(0L, -1L).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=$raw") { SequenceNumber.createOrElse(raw) { invalid } }
        }
    }

    @Test
    fun `next adds one and first is one`() {
        assertEquals(SequenceNumberMother.of(1), SequenceNumber.first())
        assertEquals(SequenceNumberMother.of(6), SequenceNumberMother.of(5).next())
    }

    @Test
    fun `a last seen sequence accepts zero and positives`() {
        assertEquals(0, LastSeenSequenceMother.of(0).value)
        assertEquals(12, LastSeenSequenceMother.of(12).value)
    }

    @Test
    fun `a last seen sequence rejects negatives`() {
        assertFailsWith<IllegalArgumentException> { LastSeenSequence.createOrElse(-1) { invalid } }
    }

    @Test
    fun `none is zero and of a sequence number keeps its value`() {
        assertEquals(LastSeenSequenceMother.of(0), LastSeenSequence.none())
        assertEquals(LastSeenSequenceMother.of(9), LastSeenSequence.of(SequenceNumberMother.of(9)))
    }

    @Test
    fun `a page size accepts one to one hundred`() {
        assertEquals(1, PageSizeMother.of(1).value)
        assertEquals(100, PageSizeMother.of(100).value)
    }

    @Test
    fun `a page size rejects values outside one to one hundred`() {
        listOf(0, -1, 101).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=$raw") { PageSize.createOrElse(raw) { invalid } }
        }
    }

    @Test
    fun `a progress version accepts zero and positives`() {
        assertEquals(0, ProgressVersionMother.of(0).value)
        assertEquals(5, ProgressVersionMother.of(5).value)
    }

    @Test
    fun `a progress version rejects negatives`() {
        assertFailsWith<IllegalArgumentException> { ProgressVersion.createOrElse(-1) { invalid } }
    }

    @Test
    fun `an event type rejects blank values and accepts a name`() {
        listOf("", "   ").forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") { EventType.createOrElse(raw) { invalid } }
        }
        assertEquals("stage.unlocked", EventType.createOrElse("stage.unlocked") { invalid }.value)
    }

    @Test
    fun `random mothers produce valid values`() {
        assertEquals(true, SequenceNumberMother.random().value >= 1)
        assertEquals(true, PageSizeMother.random().value in 1..PageSize.MAX)
        assertEquals(true, ProgressVersionMother.random().value >= 0)
    }
}
