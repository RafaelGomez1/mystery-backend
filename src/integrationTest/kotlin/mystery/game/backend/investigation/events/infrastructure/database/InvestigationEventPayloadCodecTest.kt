package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.NoteIdMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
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

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event is encoded with only its note id`(case: BoardCase) {
        val (type, fields) = InvestigationEventPayloadCodec.encode(case.payload)

        assertEquals(case.type, type)
        assertEquals(mapOf("noteId" to case.noteId), fields)
    }

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event decodes back from its note id and ignores leftover fields`(case: BoardCase) {
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, mapOf("noteId" to case.noteId)))
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, mapOf("noteId" to case.noteId, "extra" to 1)))
    }

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event without a note id is corrupt`(case: BoardCase) = assertCorrupt(case.payload, without("noteId"))

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event with a note id that is not a uuid is corrupt`(case: BoardCase) =
        assertCorrupt(case.payload, replace("noteId", "not-a-uuid"))

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event with a note id that is not a string is corrupt`(case: BoardCase) =
        assertCorrupt(case.payload, replace("noteId", 12))

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event is encoded with only its character id`(case: AccusationCase) {
        val (type, fields) = InvestigationEventPayloadCodec.encode(case.payload)

        assertEquals(case.type, type)
        assertEquals(mapOf("characterId" to "ada"), fields)
    }

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event decodes back from its character id and ignores leftover fields`(case: AccusationCase) {
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, mapOf("characterId" to "ada")))
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, mapOf("characterId" to "ada", "extra" to 1)))
    }

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event without a character id is corrupt`(case: AccusationCase) =
        assertCorrupt(case.payload, without("characterId"))

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event with a blank character id is corrupt`(case: AccusationCase) =
        assertCorrupt(case.payload, replace("characterId", " "))

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event with a character id that is not a string is corrupt`(case: AccusationCase) =
        assertCorrupt(case.payload, replace("characterId", 12))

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

    data class BoardCase(
        val type: EventType,
        val noteId: String,
        val payload: InvestigationEventPayload,
    )

    data class AccusationCase(
        val type: EventType,
        val payload: InvestigationEventPayload,
    )

    companion object {
        @JvmStatic
        fun accusationPayloads(): List<AccusationCase> =
            listOf(
                AccusationCase(
                    EventType.AccusationSucceeded,
                    InvestigationEventPayloadMother.accusationSucceeded(CharacterIdMother.of("ada")),
                ),
                AccusationCase(
                    EventType.AccusationFailed,
                    InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada")),
                ),
            )

        @JvmStatic
        fun boardPayloads(): List<BoardCase> {
            val added = "0b9d3a5e-6c1f-4e2a-8d47-1a2b3c4d5e61"
            val edited = "5e8c7d1a-2f3b-4a96-b0c4-7d6e5f4a3b22"
            val removed = "c4a1e9f0-8b27-4d53-9e61-3f2a1b0c9d83"
            return listOf(
                BoardCase(EventType.NoteAdded, added, InvestigationEventPayloadMother.noteAddedToBoard(NoteIdMother.of(added))),
                BoardCase(EventType.NoteEdited, edited, InvestigationEventPayloadMother.noteEditedOnBoard(NoteIdMother.of(edited))),
                BoardCase(EventType.NoteRemoved, removed, InvestigationEventPayloadMother.noteRemovedFromBoard(NoteIdMother.of(removed))),
            )
        }
    }
}
