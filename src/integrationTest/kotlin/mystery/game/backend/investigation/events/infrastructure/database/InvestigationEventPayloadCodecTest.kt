package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.BoardUpdated
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InvestigationEventPayloadCodecTest {
    private val message =
        InvestigationEventPayloadMother.phoneMessageReceived(PhoneEventIdMother.of("event-1"))
    private val call =
        InvestigationEventPayloadMother.phoneCallReceived(PhoneEventIdMother.of("event-2"))

    @Test
    fun `a phone message event is encoded with only its phone event id`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(message)

        assertEquals(EventType.PhoneMessageReceived, type)
        assertEquals(mapOf("phoneEventId" to "event-1"), fields)
    }

    @Test
    fun `a phone call event is encoded with only its phone event id`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(call)

        assertEquals(EventType.PhoneCallReceived, type)
        assertEquals(mapOf("phoneEventId" to "event-2"), fields)
    }

    @Test
    fun `a board updated event is encoded with no fields`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(InvestigationEventPayloadMother.boardUpdated())

        assertEquals(EventType.BoardUpdated, type)
        assertEquals(emptyMap(), fields)
    }

    @Test
    fun `a board updated event decodes from an empty payload and ignores leftover fields`() {
        assertEquals(BoardUpdated, InvestigationEventPayloadCodec.decode(EventType.BoardUpdated, emptyMap<String, Any>()))
        assertEquals(BoardUpdated, InvestigationEventPayloadCodec.decode(EventType.BoardUpdated, mapOf("extra" to 1)))
    }

    @Test
    fun `every payload decodes back to what was encoded`() {
        (InvestigationEventPayloadMother.all() + listOf(message, call)).forEach { payload ->
            val (type, fields) = InvestigationEventPayloadCodec.encode(payload)

            assertEquals(payload, InvestigationEventPayloadCodec.decode(type, fields), "$payload")
        }
    }

    @Test
    fun `a phone event without a phone event id is corrupt`() = assertCorrupt(message, without("phoneEventId"))

    @Test
    fun `a phone event with a blank phone event id is corrupt`() = assertCorrupt(call, replace("phoneEventId", " "))

    @Test
    fun `a phone event stored with leftover fields still decodes from its phone event id`() {
        assertEquals(
            message,
            InvestigationEventPayloadCodec.decode(EventType.PhoneMessageReceived, mapOf("phoneEventId" to "event-1", "entryNumber" to 3)),
        )
        assertEquals(
            call,
            InvestigationEventPayloadCodec.decode(EventType.PhoneCallReceived, mapOf("phoneEventId" to "event-2", "entryNumber" to "x", "extra" to true)),
        )
    }

    @Test
    fun `a phone event stored with the old sender and content shape decodes from its phone event id`() {
        val old =
            mapOf(
                "phoneEventId" to "event-1",
                "sender" to mapOf("kind" to "unknown", "label" to "x"),
                "content" to mapOf("kind" to "text", "text" to "hi"),
            )

        assertEquals(message, InvestigationEventPayloadCodec.decode(EventType.PhoneMessageReceived, old))
    }

    @Test
    fun `an unknown type is corrupt`() {
        assertFailsWith<IllegalStateException> {
            InvestigationEventPayloadCodec.decode(EventType.createOrElse("phone.unknown") { error("unused") }, emptyMap<String, Any>())
        }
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
