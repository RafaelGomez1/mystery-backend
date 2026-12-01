package mystery.game.backend.investigation.events.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.ProgressVersionMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import java.time.OffsetDateTime

@WebFluxTest(controllers = [SearchInvestigationEventsController::class])
@Import(InvestigationEventExceptionHandler::class)
class SearchInvestigationEventsControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchInvestigationEventsQueryHandler

    @Test
    fun `listing events answers 200 with the whole events of every audience`() =
        runTest {
            Mockito.`when`(handler.handle(DEFAULT_QUERY)).thenReturn(listOf(unlocked(), revealed()))

            get(PATH)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(EVENTS_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `listing events without parameters searches after sequence 0 with a limit of 50`() =
        runTest {
            Mockito.`when`(handler.handle(DEFAULT_QUERY)).thenReturn(listOf(unlocked()))

            get(PATH).expectStatus().isOk

            Mockito.verify(handler).handle(SearchInvestigationEventsQuery(INVESTIGATION_ID, 0, 50))
        }

    @Test
    fun `listing events with explicit parameters passes them to the query`() =
        runTest {
            val query = SearchInvestigationEventsQuery(INVESTIGATION_ID, 7, 10)
            Mockito.`when`(handler.handle(query)).thenReturn(listOf(revealed()))

            get("$PATH?afterSequence=7&limit=10")
                .expectStatus().isOk
                .expectBody().json(
                    """
                    [
                      {
                        "investigationId": "$INVESTIGATION_ID",
                        "sequence": 8,
                        "type": "stage.solutionRevealed",
                        "audience": "DISPLAY_AND_LEAD",
                        "createdAt": "2026-11-29T09:30:00Z",
                        "payload": {"stage": "3", "progressVersion": 5}
                      }
                    ]
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )

            Mockito.verify(handler).handle(query)
        }

    @Test
    fun `listing events with none after the sequence answers 200 with an empty list`() =
        runTest {
            Mockito.`when`(handler.handle(DEFAULT_QUERY)).thenReturn(emptyList())

            get(PATH)
                .expectStatus().isOk
                .expectBody().json("[]", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation event failure is answered by the investigation event handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(DEFAULT_QUERY)).thenThrow(scenario.exception)

            get(PATH)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `a non numeric afterSequence is answered with 400 INVALID_REQUEST`() {
        get("$PATH?afterSequence=abc")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a non numeric limit is answered with 400 INVALID_REQUEST`() {
        get("$PATH?limit=many")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(DEFAULT_QUERY)).thenThrow(IllegalStateException("database down"))

            get(PATH)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun get(uri: String) = client.get().uri(uri).accept(MediaType.APPLICATION_JSON).exchange()

    private fun unlocked() =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("2"), ProgressVersionMother.of(3)),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(1),
            createdAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun revealed() =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), ProgressVersionMother.of(5)),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(8),
            createdAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    data class Scenario(
        val exception: InvestigationEventException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/events/history"
        private val DEFAULT_QUERY = SearchInvestigationEventsQuery(INVESTIGATION_ID, 0, 50)

        private val EVENTS_JSON =
            """
            [
              {
                "investigationId": "$INVESTIGATION_ID",
                "sequence": 1,
                "type": "stage.unlocked",
                "audience": "EVERYONE",
                "createdAt": "2026-11-29T09:00:00Z",
                "payload": {"stage": "2", "progressVersion": 3}
              },
              {
                "investigationId": "$INVESTIGATION_ID",
                "sequence": 8,
                "type": "stage.solutionRevealed",
                "audience": "DISPLAY_AND_LEAD",
                "createdAt": "2026-11-29T09:30:00Z",
                "payload": {"stage": "3", "progressVersion": 5}
              }
            ]
            """.trimIndent()

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidSequenceNumber(-1), HttpStatus.BAD_REQUEST, "INVALID_SEQUENCE_NUMBER", "Invalid sequence number"),
                Scenario(InvalidPageSize(0), HttpStatus.BAD_REQUEST, "INVALID_PAGE_SIZE", "Invalid page size"),
            )
    }
}
