package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals

class InvestigationEventTest {
    private val investigationId = InvestigationIdMother.random()
    private val sequence = SequenceNumberMother.of(7)

    @Test
    fun `recording normalizes the date to UTC truncated to milliseconds`() {
        val local = OffsetDateTime.parse("2026-01-01T12:00:00.123456789+02:00")

        val event =
            InvestigationEvent.record(investigationId, sequence, InvestigationEventPayloadMother.random(), local)

        assertEquals(OffsetDateTime.parse("2026-01-01T10:00:00.123Z"), event.createdAt)
        assertEquals(ZoneOffset.UTC, event.createdAt.offset)
    }

    @Test
    fun `type and audience come from the payload`() {
        InvestigationEventPayloadMother.all().forEach { payload ->
            val event = InvestigationEventMother.of(payload, investigationId, sequence)

            assertEquals(payload.type(), event.type())
            assertEquals(payload.audience(), event.audience())
        }
    }
}
