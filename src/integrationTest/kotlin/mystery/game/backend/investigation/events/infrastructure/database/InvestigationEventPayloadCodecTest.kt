package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.CharacterNameMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InvestigationEventPayloadCodecTest {
    private val message = InvestigationEventPayloadMother.phoneMessageReceived(
        id = PhoneEventIdMother.of("event-1"),
        sender = PhoneSenderMother.known(CharacterIdMother.of("character-1"), CharacterNameMother.of("Ada")),
        content = PhoneMessageContentMother.text(MessageTextMother.of("Meet me at the pier")),
    )
    private val call = InvestigationEventPayloadMother.phoneCallReceived(
        id = PhoneEventIdMother.of("event-2"),
        caller = PhoneSenderMother.unknown(SenderLabelMother.of("Unknown number")),
        recording = MediaKeyMother.of("calls/one.mp3"),
    )

    @Test
    fun `a text message from a known sender is encoded with its stored shape`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(message)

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
    fun `an image message and a voice note message are encoded with their kind and key`() {
        val image = InvestigationEventPayloadMother.phoneMessageReceived(content = PhoneMessageContentMother.image(MediaKeyMother.of("img/a.png")))
        val voice = InvestigationEventPayloadMother.phoneMessageReceived(content = PhoneMessageContentMother.voiceNote(MediaKeyMother.of("voice/a.mp3")))

        assertEquals(mapOf("kind" to "image", "key" to "img/a.png"), InvestigationEventPayloadCodec.encode(image).second["content"])
        assertEquals(mapOf("kind" to "voiceNote", "key" to "voice/a.mp3"), InvestigationEventPayloadCodec.encode(voice).second["content"])
    }

    @Test
    fun `a call from an unknown caller is encoded with its stored shape`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(call)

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
    fun `every payload decodes back to what was encoded`() {
        (InvestigationEventPayloadMother.all() + listOf(message, call) + variants()).forEach { payload ->
            val (type, fields) = InvestigationEventPayloadCodec.encode(payload)

            assertEquals(payload, InvestigationEventPayloadCodec.decode(type, fields), "$payload")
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
    fun `a sender without a kind is corrupt`() = assertCorrupt(message, replace("sender", mapOf("label" to "x")))

    @Test
    fun `a known sender without a character id is corrupt`() =
        assertCorrupt(message, replace("sender", mapOf("kind" to "known", "name" to "Ada")))

    @Test
    fun `a known sender without a name is corrupt`() =
        assertCorrupt(message, replace("sender", mapOf("kind" to "known", "characterId" to "c1")))

    @Test
    fun `a known sender with a blank name is corrupt`() =
        assertCorrupt(message, replace("sender", mapOf("kind" to "known", "characterId" to "c1", "name" to " ")))

    @Test
    fun `an unknown sender without a label is corrupt`() = assertCorrupt(message, replace("sender", mapOf("kind" to "unknown")))

    @Test
    fun `content of an unknown kind is corrupt`() =
        assertCorrupt(message, replace("content", mapOf("kind" to "video", "key" to "a.mp4")))

    @Test
    fun `text content without text is corrupt`() = assertCorrupt(message, replace("content", mapOf("kind" to "text")))

    @Test
    fun `text content with blank text is corrupt`() = assertCorrupt(message, replace("content", mapOf("kind" to "text", "text" to "")))

    @Test
    fun `image content without a key is corrupt`() = assertCorrupt(message, replace("content", mapOf("kind" to "image")))

    @Test
    fun `voice note content with a key that escapes the storage is corrupt`() =
        assertCorrupt(message, replace("content", mapOf("kind" to "voiceNote", "key" to "../secret")))

    @Test
    fun `a call without a phone event id is corrupt`() = assertCorrupt(call, without("phoneEventId"))

    @Test
    fun `a call without a caller is corrupt`() = assertCorrupt(call, without("caller"))

    @Test
    fun `a call whose caller is of an unknown kind is corrupt`() =
        assertCorrupt(call, replace("caller", mapOf("kind" to "robot")))

    @Test
    fun `a call without a recording is corrupt`() = assertCorrupt(call, without("recording"))

    @Test
    fun `a call with a recording that is not a string is corrupt`() = assertCorrupt(call, replace("recording", 7))

    @Test
    fun `a call with an invalid recording key is corrupt`() = assertCorrupt(call, replace("recording", "a//b"))

    @Test
    fun `an unknown type is corrupt`() {
        assertFailsWith<IllegalStateException> {
            InvestigationEventPayloadCodec.decode(EventType.createOrElse("phone.unknown") { error("unused") }, emptyMap<String, Any>())
        }
    }

    private fun variants(): List<InvestigationEventPayload> =
        listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown()).flatMap { sender ->
            listOf(
                PhoneMessageContentMother.text(),
                PhoneMessageContentMother.image(),
                PhoneMessageContentMother.voiceNote(),
            ).map { content -> InvestigationEventPayloadMother.phoneMessageReceived(sender = sender, content = content) } +
                InvestigationEventPayloadMother.phoneCallReceived(caller = sender)
        }

    private fun without(field: String): (Map<String, Any>) -> Map<String, Any> = { it - field }

    private fun replace(
        field: String,
        value: Any,
    ): (Map<String, Any>) -> Map<String, Any> = { it + (field to value) }

    private fun assertCorrupt(
        payload: InvestigationEventPayload,
        corrupt: (Map<String, Any>) -> Map<String, Any>,
    ) {
        val (type, fields) = InvestigationEventPayloadCodec.encode(payload)
        assertFailsWith<IllegalStateException> { InvestigationEventPayloadCodec.decode(type, corrupt(fields)) }
    }
}
