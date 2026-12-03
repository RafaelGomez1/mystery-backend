package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.EventDelayMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DelayedEventTest {
    private val invalid = IllegalArgumentException("invalid")

    @Test
    fun `an event delay accepts zero and positive seconds`() {
        assertEquals(Duration.ZERO, EventDelayMother.of(0).value)
        assertEquals(Duration.ofSeconds(90), EventDelayMother.of(90).value)
    }

    @Test
    fun `an event delay rejects negative seconds`() {
        assertFailsWith<IllegalArgumentException> { EventDelay.createOrElse(-1) { invalid } }
    }

    @Test
    fun `only a zero delay is immediate`() {
        assertTrue(EventDelayMother.immediate().isImmediate())
        assertFalse(EventDelayMother.of(1).isImmediate())
    }

    @Test
    fun `a delayed event id accepts a uuid and rejects anything else`() {
        val uuid = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        assertEquals(uuid, DelayedEventIdMother.of(uuid).value.toString())
        listOf("", "  ", "not-a-uuid").forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") { DelayedEventId.createOrElse(raw) { invalid } }
        }
    }

    @Test
    fun `a media key accepts a path of segments`() {
        assertEquals("cases/audio/call.mp3", MediaKeyMother.of("cases/audio/call.mp3").value)
        assertEquals("call.mp3", MediaKeyMother.of("call.mp3").value)
    }

    @Test
    fun `a media key rejects blank values empty segments and path traversal`() {
        listOf("", "  ", "/call.mp3", "a//b.png", "a/", "../a.png", "a/../b.png", "./a.png").forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") { MediaKey.createOrElse(raw) { invalid } }
        }
    }

    @Test
    fun `phone text values reject blank input`() {
        assertFailsWith<IllegalArgumentException> { PhoneEventId.createOrElse(" ") { invalid } }
        assertFailsWith<IllegalArgumentException> { CharacterId.createOrElse(" ") { invalid } }
        assertFailsWith<IllegalArgumentException> { CharacterName.createOrElse(" ") { invalid } }
        assertFailsWith<IllegalArgumentException> { SenderLabel.createOrElse(" ") { invalid } }
        assertFailsWith<IllegalArgumentException> { MessageText.createOrElse(" ") { invalid } }
        assertEquals("c-1", CharacterIdMother.of("c-1").value)
        assertEquals("hello", MessageTextMother.of("hello").value)
        assertEquals("e-1", PhoneEventIdMother.of("e-1").value)
    }

    @Test
    fun `scheduling sets the visibility date to the date plus the delay in UTC truncated to milliseconds`() {
        val at = OffsetDateTime.parse("2030-03-01T12:00:00.123456+02:00")
        val payload = EventContentMother.notice(InvestigationEventPayloadMother.hintRevealed())
        val id = DelayedEventIdMother.random()
        val investigationId = InvestigationIdMother.random()
        val owner = UserIdMother.random()

        val event = DelayedEvent.schedule(id, investigationId, owner, payload, EventDelayMother.of(90), at)

        assertEquals(OffsetDateTime.of(2030, 3, 1, 10, 1, 30, 123_000_000, ZoneOffset.UTC), event.visibleAt)
        assertEquals(ZoneOffset.UTC, event.visibleAt.offset)
        assertEquals(DelayedEvent.restore(id, investigationId, owner, payload, event.visibleAt), event)
    }

    @Test
    fun `scheduling keeps a phone message or call content untouched until it is promoted`() {
        listOf(EventContentMother.phoneMessage(), EventContentMother.phoneCall()).forEach { content ->
            val event =
                DelayedEvent.schedule(
                    DelayedEventIdMother.random(),
                    InvestigationIdMother.random(),
                    UserIdMother.random(),
                    content,
                    EventDelayMother.of(30),
                    OffsetDateTime.parse("2030-03-01T12:00:00Z"),
                )

            assertEquals(content, event.payload)
        }
    }

    @Test
    fun `a phone entry number accepts one and above and rejects zero and negatives`() {
        assertEquals(1, PhoneEntryNumberMother.of(1).value)
        listOf(0, -1).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("raw=[$raw]") { PhoneEntryNumber.createOrElse(raw) { invalid } }
        }
    }

    @Test
    fun `restoring normalizes the visibility date to UTC milliseconds`() {
        val event = DelayedEventMother.random(visibleAt = OffsetDateTime.parse("2030-03-01T12:00:00.987654+02:00"))

        assertEquals(OffsetDateTime.of(2030, 3, 1, 10, 0, 0, 987_000_000, ZoneOffset.UTC), event.visibleAt)
    }
}
