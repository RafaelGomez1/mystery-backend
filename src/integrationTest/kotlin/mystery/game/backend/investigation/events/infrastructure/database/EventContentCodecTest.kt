package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationNotice
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.CharacterNameMother
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EventContentCodecTest {
    private val message =
        EventContentMother.phoneMessage(
            id = PhoneEventIdMother.of("event-1"),
            sender = PhoneSenderMother.known(CharacterIdMother.of("character-1"), CharacterNameMother.of("Ada")),
            content = PhoneMessageContentMother.text(MessageTextMother.of("Meet me at the pier")),
        )
    private val call =
        EventContentMother.phoneCall(
            id = PhoneEventIdMother.of("event-2"),
            caller = PhoneSenderMother.unknown(SenderLabelMother.of("Unknown number")),
            recording = MediaKeyMother.of("calls/one.mp3"),
        )

    @Test
    fun `a text message from a known sender keeps its stored shape`() {
        val (type, fields) = EventContentCodec.encode(message)

        assertEquals(EventType.PhoneMessageReceived, type)
        assertEquals(
            mapOf(
                "phoneEventId" to "event-1",
                "sender" to mapOf("kind" to "known", "characterId" to "character-1", "name" to "Ada"),
                "content" to mapOf("kind" to "text", "text" to "Meet me at the pier"),
            ),
            fields,
        )
    }

    @Test
    fun `an image message and a voice note message keep their kind and key`() {
        val image = EventContentMother.phoneMessage(content = PhoneMessageContentMother.image(MediaKeyMother.of("img/a.png")))
        val voice = EventContentMother.phoneMessage(content = PhoneMessageContentMother.voiceNote(MediaKeyMother.of("voice/a.mp3")))

        assertEquals(mapOf("kind" to "image", "key" to "img/a.png"), EventContentCodec.encode(image).second["content"])
        assertEquals(mapOf("kind" to "voiceNote", "key" to "voice/a.mp3"), EventContentCodec.encode(voice).second["content"])
    }

    @Test
    fun `a call from an unknown caller keeps its stored shape`() {
        val (type, fields) = EventContentCodec.encode(call)

        assertEquals(EventType.PhoneCallReceived, type)
        assertEquals(
            mapOf(
                "phoneEventId" to "event-2",
                "caller" to mapOf("kind" to "unknown", "label" to "Unknown number"),
                "recording" to "calls/one.mp3",
            ),
            fields,
        )
    }

    @Test
    fun `a notice is stored exactly as its event payload`() {
        InvestigationEventPayloadMother.all().filterIsInstance<InvestigationNotice>()
            .forEach { payload ->
                assertEquals(InvestigationEventPayloadCodec.encode(payload), EventContentCodec.encode(EventContent.Notice(payload)), "$payload")
            }
    }

    @Test
    fun `a stored type that decodes to a phone payload is not a notice`() {
        assertFailsWith<IllegalStateException> {
            EventContentCodec.decode(EventType.PhoneMessageReceived, mapOf("phoneEventId" to "event-1"))
        }
    }

    @Test
    fun `a stored notice decodes to a notice`() {
        InvestigationEventPayloadMother.all().filterIsInstance<InvestigationNotice>().forEach { payload ->
            val (type, fields) = InvestigationEventPayloadCodec.encode(payload)

            assertEquals(EventContent.Notice(payload), EventContentCodec.decode(type, fields), "$payload")
        }
    }

    @Test
    fun `every content decodes back to what was encoded`() {
        (EventContentMother.all() + listOf(message, call) + variants()).forEach { content ->
            val (type, fields) = EventContentCodec.encode(content)

            assertEquals(content, EventContentCodec.decode(type, fields), "$content")
        }
    }

    @Test
    fun `a message without a phone event id is corrupt`() = assertCorrupt(message, without("phoneEventId"))

    @Test
    fun `a message without a sender is corrupt`() = assertCorrupt(message, without("sender"))

    @Test
    fun `a message whose sender is not an object is corrupt`() = assertCorrupt(message, replace("sender", "Ada"))

    @Test
    fun `a message without content is corrupt`() = assertCorrupt(message, without("content"))

    @Test
    fun `a sender of an unknown kind is corrupt`() =
        assertCorrupt(message, replace("sender", mapOf("kind" to "robot", "label" to "x")))

    @Test
    fun `a known sender without a name is corrupt`() =
        assertCorrupt(message, replace("sender", mapOf("kind" to "known", "characterId" to "c1")))

    @Test
    fun `an unknown sender without a label is corrupt`() = assertCorrupt(message, replace("sender", mapOf("kind" to "unknown")))

    @Test
    fun `content of an unknown kind is corrupt`() =
        assertCorrupt(message, replace("content", mapOf("kind" to "video", "key" to "a.mp4")))

    @Test
    fun `text content with blank text is corrupt`() = assertCorrupt(message, replace("content", mapOf("kind" to "text", "text" to "")))

    @Test
    fun `voice note content with a key that escapes the storage is corrupt`() =
        assertCorrupt(message, replace("content", mapOf("kind" to "voiceNote", "key" to "../secret")))

    @Test
    fun `a call without a caller is corrupt`() = assertCorrupt(call, without("caller"))

    @Test
    fun `a call without a recording is corrupt`() = assertCorrupt(call, without("recording"))

    @Test
    fun `a call with an invalid recording key is corrupt`() = assertCorrupt(call, replace("recording", "a//b"))

    @Test
    fun `an unknown type is corrupt`() {
        assertFailsWith<IllegalStateException> {
            EventContentCodec.decode(EventType.createOrElse("phone.unknown") { error("unused") }, emptyMap<String, Any>())
        }
    }

    private fun variants(): List<EventContent> =
        listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown()).flatMap { sender ->
            listOf(PhoneMessageContentMother.text(), PhoneMessageContentMother.image(), PhoneMessageContentMother.voiceNote())
                .map { content -> EventContentMother.phoneMessage(sender = sender, content = content) } +
                EventContentMother.phoneCall(caller = sender)
        }

    private fun without(field: String): (Map<String, Any>) -> Map<String, Any> = { it - field }

    private fun replace(
        field: String,
        value: Any,
    ): (Map<String, Any>) -> Map<String, Any> = { it + (field to value) }

    private fun assertCorrupt(
        content: EventContent,
        corrupt: (Map<String, Any>) -> Map<String, Any>,
    ) {
        val (type, fields) = EventContentCodec.encode(content)
        assertFailsWith<IllegalStateException> { EventContentCodec.decode(type, corrupt(fields)) }
    }
}
