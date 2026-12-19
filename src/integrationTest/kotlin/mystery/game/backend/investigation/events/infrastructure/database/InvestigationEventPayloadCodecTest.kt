package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.mother.AttemptsLeftMother
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.DetectiveNameMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.MemberIdMother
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

    @Test
    fun `the intro started event is encoded with no fields`() {
        val (type, fields) = InvestigationEventPayloadCodec.encode(InvestigationEventPayloadMother.introStarted())

        assertEquals(EventType.IntroStarted, type)
        assertEquals(emptyMap<String, Any>(), fields)
    }

    @Test
    fun `the intro started event decodes back from no fields and ignores leftover fields`() {
        assertEquals(InvestigationEventPayloadMother.introStarted(), InvestigationEventPayloadCodec.decode(EventType.IntroStarted, emptyMap<String, Any>()))
        assertEquals(InvestigationEventPayloadMother.introStarted(), InvestigationEventPayloadCodec.decode(EventType.IntroStarted, mapOf("extra" to 1)))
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
    fun `an accusation event is encoded with its character id and, when failed, the attempts left`(case: AccusationCase) {
        val (type, fields) = InvestigationEventPayloadCodec.encode(case.payload)

        assertEquals(case.type, type)
        assertEquals(case.fields, fields)
    }

    @ParameterizedTest
    @MethodSource("accusationPayloads")
    fun `an accusation event decodes back from its character id and ignores leftover fields`(case: AccusationCase) {
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, case.fields))
        assertEquals(case.payload, InvestigationEventPayloadCodec.decode(case.type, case.fields + ("extra" to 1)))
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
    fun `a failed accusation without valid attempts left is corrupt`() {
        val failed = InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada"), AttemptsLeftMother.of(2))

        assertCorrupt(failed, without("attemptsLeft"))
        assertCorrupt(failed, replace("attemptsLeft", -1))
        assertCorrupt(failed, replace("attemptsLeft", "2"))
    }

    @Test
    fun `an accusation started event is encoded with an empty payload and decodes back ignoring leftover fields`() {
        val started = InvestigationEventPayloadMother.accusationStarted()

        assertEquals(EventType.AccusationStarted to emptyMap(), InvestigationEventPayloadCodec.encode(started))
        assertEquals(started, InvestigationEventPayloadCodec.decode(EventType.AccusationStarted, emptyMap<String, Any>()))
        assertEquals(started, InvestigationEventPayloadCodec.decode(EventType.AccusationStarted, mapOf("extra" to 1)))
    }

    @Test
    fun `a member joined as lead or display is encoded with its member id and role only`() {
        assertEquals(
            EventType.MemberJoined to mapOf("memberId" to MEMBER, "role" to "lead"),
            InvestigationEventPayloadCodec.encode(InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(MEMBER), JoinedRoleMother.lead())),
        )
        assertEquals(
            EventType.MemberJoined to mapOf("memberId" to MEMBER, "role" to "display"),
            InvestigationEventPayloadCodec.encode(InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(MEMBER), JoinedRoleMother.display())),
        )
    }

    @Test
    fun `a member joined as detective is encoded with its detective name`() {
        val payload =
            InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(MEMBER), JoinedRoleMother.detective(DetectiveNameMother.of("Bold Fox")))

        assertEquals(
            EventType.MemberJoined to mapOf("memberId" to MEMBER, "role" to "detective", "detectiveName" to "Bold Fox"),
            InvestigationEventPayloadCodec.encode(payload),
        )
    }

    @Test
    fun `a member removed is encoded with only its member id`() {
        assertEquals(
            EventType.MemberRemoved to mapOf("memberId" to MEMBER),
            InvestigationEventPayloadCodec.encode(InvestigationEventPayloadMother.memberRemoved(MemberIdMother.of(MEMBER))),
        )
    }

    @Test
    fun `a member joined decodes back for every role and ignores a detective name on lead and display`() {
        listOf(JoinedRoleMother.lead(), JoinedRoleMother.display(), JoinedRoleMother.detective()).forEach { role ->
            val payload = InvestigationEventPayloadMother.memberJoined(role = role)
            val (type, fields) = InvestigationEventPayloadCodec.encode(payload)

            assertEquals(payload, InvestigationEventPayloadCodec.decode(type, fields + ("extra" to 1)))
        }
        val lead = InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(MEMBER), JoinedRoleMother.lead())
        assertEquals(
            lead,
            InvestigationEventPayloadCodec.decode(EventType.MemberJoined, mapOf("memberId" to MEMBER, "role" to "lead", "detectiveName" to "Bold Fox")),
        )
    }

    @Test
    fun `a member joined without a member id, with an invalid one or without a role is corrupt`() {
        val joined = InvestigationEventPayloadMother.memberJoined(role = JoinedRoleMother.lead())

        assertCorrupt(joined, without("memberId"))
        assertCorrupt(joined, replace("memberId", "not-a-uuid"))
        assertCorrupt(joined, replace("memberId", 12))
        assertCorrupt(joined, without("role"))
        assertCorrupt(joined, replace("role", "owner"))
        assertCorrupt(joined, replace("role", 3))
    }

    @Test
    fun `a detective that joined without a valid name is corrupt`() {
        val joined = InvestigationEventPayloadMother.memberJoined(role = JoinedRoleMother.detective())

        assertCorrupt(joined, without("detectiveName"))
        assertCorrupt(joined, replace("detectiveName", " "))
        assertCorrupt(joined, replace("detectiveName", 12))
    }

    @Test
    fun `a member removed without a valid member id is corrupt`() {
        val removed = InvestigationEventPayloadMother.memberRemoved()

        assertCorrupt(removed, without("memberId"))
        assertCorrupt(removed, replace("memberId", "not-a-uuid"))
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

    data class BoardCase(
        val type: EventType,
        val noteId: String,
        val payload: InvestigationEventPayload,
    )

    data class AccusationCase(
        val type: EventType,
        val payload: InvestigationEventPayload,
        val fields: Map<String, Any>,
    )

    companion object {
        private const val MEMBER = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"

        @JvmStatic
        fun accusationPayloads(): List<AccusationCase> =
            listOf(
                AccusationCase(
                    EventType.AccusationSucceeded,
                    InvestigationEventPayloadMother.accusationSucceeded(CharacterIdMother.of("ada")),
                    mapOf("characterId" to "ada"),
                ),
                AccusationCase(
                    EventType.AccusationFailed,
                    InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada"), AttemptsLeftMother.of(2)),
                    mapOf("characterId" to "ada", "attemptsLeft" to 2),
                ),
                AccusationCase(
                    EventType.AccusationAttemptsExhausted,
                    InvestigationEventPayloadMother.accusationAttemptsExhausted(CharacterIdMother.of("ada")),
                    mapOf("characterId" to "ada"),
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
