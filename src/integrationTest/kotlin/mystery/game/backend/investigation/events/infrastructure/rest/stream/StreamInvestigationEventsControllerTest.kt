package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQuery
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.ProgressVersionMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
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

    @Test
    fun `subscribing answers 200 with a server-sent event per new event carrying its sequence and type`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            val response = stream("$PATH?role=DISPLAY")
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
                  "payload": {"stage": "2", "progressVersion": 3},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `a detective is not sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream("$PATH?role=DETECTIVE"))

            assertEquals("2", event.id())
            assertEquals("stage.unlocked", event.event())
        }

    @Test
    fun `a lead detective is sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream("$PATH?role=LEAD"))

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

            val event = firstEvent(stream("$PATH?role=LEAD", lastEventIdHeader = "7"))

            assertEquals("8", event.id())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$INVESTIGATION_ID",
                  "sequence": 8,
                  "type": "stage.solutionRevealed",
                  "audience": "DISPLAY_AND_LEAD",
                  "createdAt": "2026-11-29T09:30:00Z",
                  "payload": {"stage": "3", "progressVersion": 5},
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

            val event = firstEvent(stream("$PATH?role=LEAD&lastEventId=3", lastEventIdHeader = "7"))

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
            val uri = scenario.lastEventId?.let { "$PATH?role=DISPLAY&lastEventId=$it" } ?: "$PATH?role=DISPLAY"

            client.get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `a missing role is answered with 400 INVALID_REQUEST`() {
        client.get().uri(PATH).accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `an unknown role is answered with 400 INVALID_REQUEST`() {
        client.get().uri("$PATH?role=SPECTATOR").accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a non numeric lastEventId is answered with 400 INVALID_REQUEST`() {
        client.get().uri("$PATH?role=DISPLAY&lastEventId=abc").accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a non numeric Last-Event-ID header is answered with 400 INVALID_REQUEST`() {
        client.get().uri("$PATH?role=DISPLAY").accept(MediaType.TEXT_EVENT_STREAM)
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

            client.get().uri("$PATH?role=DISPLAY").accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun stream(
        uri: String,
        lastEventIdHeader: String? = null,
    ): WebTestClient.ResponseSpec =
        client.get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM)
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
        Mockito.verifyNoInteractions(searchHandler, latestHandler)
    }

    private fun unlocked(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("2"), ProgressVersionMother.of(3)),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun revealed(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), ProgressVersionMother.of(5)),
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
