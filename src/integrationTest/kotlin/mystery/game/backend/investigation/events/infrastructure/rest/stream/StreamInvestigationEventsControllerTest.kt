package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQuery
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommand
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.CharacterNameMother
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.test.assertEquals

@WebFluxTest(controllers = [StreamInvestigationEventsController::class])
@Import(InvestigationEventExceptionHandler::class)
class StreamInvestigationEventsControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var searchHandler: SearchInvestigationEventsQueryHandler

    @MockitoBean
    private lateinit var latestHandler: FindLatestSequenceQueryHandler

    @MockitoBean
    private lateinit var promoteHandler: PromoteDueDelayedEventsCommandHandler

    @Test
    fun `subscribing answers 200 with a server-sent event per new event carrying its sequence and type`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            val response = stream(PATH, ParticipantRole.DISPLAY)
            val event = firstEvent(response)

            assertEquals("1", event.id())
            assertEquals("stage.unlocked", event.event())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "stage.unlocked",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T09:00:00Z",
                  "payload": {"stage": "2", "hint": null, "phoneEventId": null, "sender": null, "content": null, "caller": null, "recording": null},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the ended event is sent to a detective with no payload facts`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, ended(1))
            stubSearch(after = 1, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.DETECTIVE))

            assertEquals("1", event.id())
            assertEquals("investigation.ended", event.event())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "investigation.ended",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T10:30:00Z",
                  "payload": {"stage": null, "hint": null, "phoneEventId": null, "sender": null, "content": null, "caller": null, "recording": null},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `a display is sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.DISPLAY))

            assertEquals("1", event.id())
            assertEquals("stage.solutionRevealed", event.event())
        }

    @Test
    fun `a detective is not sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.DETECTIVE))

            assertEquals("2", event.id())
            assertEquals("stage.unlocked", event.event())
        }

    @Test
    fun `a lead is sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.LEAD))

            assertEquals("1", event.id())
            assertEquals("stage.solutionRevealed", event.event())
        }

    @Test
    fun `the Last-Event-ID header replays the missed events flagged as replayed`() =
        runTest {
            stubLatest(8)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8))
            stubSearch(after = 8, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.LEAD, lastEventIdHeader = "7"))

            assertEquals("8", event.id())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 8,
                  "type": "stage.solutionRevealed",
                  "audience": "DISPLAY_AND_LEAD",
                  "createdAt": "2026-11-29T09:30:00Z",
                  "payload": {"stage": "3", "hint": null, "phoneEventId": null, "sender": null, "content": null, "caller": null, "recording": null},
                  "replayed": true
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the lastEventId parameter replays the missed events and the header wins over it`() =
        runTest {
            stubLatest(8)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8))
            stubSearch(after = 8, limit = 100)

            val event = firstEvent(stream("$PATH?lastEventId=3", ParticipantRole.LEAD, lastEventIdHeader = "7"))

            assertEquals("8", event.id())
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation event failure is answered by the investigation event handler`(scenario: Scenario) =
        runTest {
            stubLatest(0)
            if (scenario.lastEventId == null) {
                Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(INVESTIGATION_ID))).thenThrow(scenario.exception)
            } else {
                Mockito.`when`(searchHandler.handle(SearchInvestigationEventsQuery(INVESTIGATION_ID, scenario.lastEventId, 1)))
                    .thenThrow(scenario.exception)
            }
            val uri = scenario.lastEventId?.let { "$PATH?lastEventId=$it" } ?: PATH

            participant(ParticipantRole.DISPLAY).get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `subscribing without the seat cookie is answered with 401 UNAUTHORIZED`() {
        client.get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a seat of another investigation is answered with 500 without leaking its message`() {
        participant(ParticipantRole.LEAD, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a path spelled in uppercase reaches the same investigation as its canonical seat`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            val response =
                participant(ParticipantRole.DISPLAY)
                    .get().uri(PATH.replace(INVESTIGATION_ID, INVESTIGATION_ID.uppercase())).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                    .expectStatus().isOk
            val event = firstEvent(response)

            assertEquals("1", event.id())
        }

    @Test
    fun `a non numeric lastEventId is answered with 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri("$PATH?lastEventId=abc").accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a non numeric Last-Event-ID header is answered with 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM)
            .header("Last-Event-ID", "abc").exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(INVESTIGATION_ID)))
                .thenThrow(IllegalStateException("database down"))

            participant(ParticipantRole.DISPLAY).get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `subscribing promotes the due delayed events of the investigation before reading the log`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            firstEvent(stream(PATH, ParticipantRole.DISPLAY))

            Mockito.verify(promoteHandler, Mockito.atLeastOnce()).handle(PromoteDueDelayedEventsCommand(INVESTIGATION_ID))
        }

    @Test
    fun `a failing promotion while subscribing is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(promoteHandler.handle(PromoteDueDelayedEventsCommand(INVESTIGATION_ID)))
                .thenThrow(IllegalStateException("database down"))

            participant(ParticipantRole.DISPLAY).get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchHandler, latestHandler)
        }

    @Test
    fun `a phone text message from a known character is streamed with its sender and content`() =
        runTest {
            val event =
                phoneEvent(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        id = PhoneEventIdMother.of("message-1"),
                        sender = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada")),
                        content = PhoneMessageContentMother.text(MessageTextMother.of("Meet me at the pier")),
                    ),
                )

            assertStreamedPhoneEvent(
                event,
                "phone.messageReceived",
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "phone.messageReceived",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {
                    "stage": null,
                    "hint": null,
                    "phoneEventId": "message-1",
                    "sender": {"type": "known", "characterId": "ada", "name": "Ada"},
                    "content": {"type": "text", "text": "Meet me at the pier"},
                    "caller": null,
                    "recording": null
                  },
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a phone image message from an unknown sender is streamed with its label and key`() =
        runTest {
            val event =
                phoneEvent(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        id = PhoneEventIdMother.of("message-2"),
                        sender = PhoneSenderMother.unknown(SenderLabelMother.of("Unknown number")),
                        content = PhoneMessageContentMother.image(MediaKeyMother.of("cases/a/photo.png")),
                    ),
                )

            assertStreamedPhoneEvent(
                event,
                "phone.messageReceived",
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "phone.messageReceived",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {
                    "stage": null,
                    "hint": null,
                    "phoneEventId": "message-2",
                    "sender": {"type": "unknown", "label": "Unknown number"},
                    "content": {"type": "image", "key": "cases/a/photo.png"},
                    "caller": null,
                    "recording": null
                  },
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a phone voice note message is streamed with its key`() =
        runTest {
            val event =
                phoneEvent(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        id = PhoneEventIdMother.of("message-3"),
                        sender = PhoneSenderMother.known(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob")),
                        content = PhoneMessageContentMother.voiceNote(MediaKeyMother.of("cases/a/note.mp3")),
                    ),
                )

            assertStreamedPhoneEvent(
                event,
                "phone.messageReceived",
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "phone.messageReceived",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {
                    "stage": null,
                    "hint": null,
                    "phoneEventId": "message-3",
                    "sender": {"type": "known", "characterId": "bob", "name": "Bob"},
                    "content": {"type": "voiceNote", "key": "cases/a/note.mp3"},
                    "caller": null,
                    "recording": null
                  },
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a phone call from a known character is streamed with its caller and recording`() =
        runTest {
            val event =
                phoneEvent(
                    InvestigationEventPayloadMother.phoneCallReceived(
                        id = PhoneEventIdMother.of("call-1"),
                        caller = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada")),
                        recording = MediaKeyMother.of("cases/a/call.mp3"),
                    ),
                )

            assertStreamedPhoneEvent(
                event,
                "phone.callReceived",
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "phone.callReceived",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {
                    "stage": null,
                    "hint": null,
                    "phoneEventId": "call-1",
                    "sender": null,
                    "content": null,
                    "caller": {"type": "known", "characterId": "ada", "name": "Ada"},
                    "recording": "cases/a/call.mp3"
                  },
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a phone call from an unknown caller is streamed with its label`() =
        runTest {
            val event =
                phoneEvent(
                    InvestigationEventPayloadMother.phoneCallReceived(
                        id = PhoneEventIdMother.of("call-2"),
                        caller = PhoneSenderMother.unknown(SenderLabelMother.of("Blocked")),
                        recording = MediaKeyMother.of("cases/a/call2.mp3"),
                    ),
                )

            assertStreamedPhoneEvent(
                event,
                "phone.callReceived",
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 1,
                  "type": "phone.callReceived",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {
                    "stage": null,
                    "hint": null,
                    "phoneEventId": "call-2",
                    "sender": null,
                    "content": null,
                    "caller": {"type": "unknown", "label": "Blocked"},
                    "recording": "cases/a/call2.mp3"
                  },
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a detective is sent phone events because their audience is everyone`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), phoneEvent(InvestigationEventPayloadMother.phoneCallReceived()))
            stubSearch(after = 1, limit = 100)

            val event = firstEvent(stream(PATH, ParticipantRole.DETECTIVE))

            assertEquals("phone.callReceived", event.event())
        }

    private suspend fun assertStreamedPhoneEvent(
        event: InvestigationEvent,
        type: String,
        expectedJson: String,
    ) {
        stubLatest(0)
        stubSearch(after = 0, limit = 100, event)
        stubSearch(after = 1, limit = 100)

        val streamed = firstEvent(stream(PATH, ParticipantRole.DISPLAY))

        assertEquals("1", streamed.id())
        assertEquals(type, streamed.event())
        JSONAssert.assertEquals(expectedJson, streamed.data(), JSONCompareMode.STRICT)
    }

    private fun phoneEvent(payload: InvestigationEventPayload) =
        InvestigationEventMother.of(
            payload = payload,
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(1),
            createdAt = OffsetDateTime.parse("2026-11-29T11:00:00Z"),
        )

    private fun participant(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient = client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, role)))

    private fun stream(
        uri: String,
        role: ParticipantRole,
        lastEventIdHeader: String? = null,
    ): WebTestClient.ResponseSpec =
        participant(role).get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM)
            .headers { headers -> lastEventIdHeader?.let { headers.set("Last-Event-ID", it) } }
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)

    private fun firstEvent(response: WebTestClient.ResponseSpec): ServerSentEvent<String> =
        response
            .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
            .responseBody
            .filter { it.data() != null }
            .next()
            .block(Duration.ofSeconds(10))!!

    private suspend fun stubLatest(sequence: Long) {
        Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(INVESTIGATION_ID)))
            .thenReturn(LastSeenSequenceMother.of(sequence))
    }

    private suspend fun stubSearch(
        after: Long,
        limit: Int,
        vararg events: InvestigationEvent,
    ) {
        Mockito.`when`(searchHandler.handle(SearchInvestigationEventsQuery(INVESTIGATION_ID, after, limit)))
            .thenReturn(events.toList())
    }

    private fun verifyNoHandlerCalls() {
        Mockito.verifyNoInteractions(searchHandler, latestHandler, promoteHandler)
    }

    private fun unlocked(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("2")),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun ended(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.investigationEnded(),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T10:30:00Z"),
        )

    private fun revealed(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3")),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    data class Scenario(
        val exception: InvestigationEventException,
        val lastEventId: Long?,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/events"

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), null, HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidSequenceNumber(-1), 7, HttpStatus.BAD_REQUEST, "INVALID_SEQUENCE_NUMBER", "Invalid sequence number"),
            )
    }
}
