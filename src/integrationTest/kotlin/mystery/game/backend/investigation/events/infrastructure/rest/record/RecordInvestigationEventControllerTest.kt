package mystery.game.backend.investigation.events.infrastructure.rest.record

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageSolutionRevealed
import mystery.game.backend.investigation.events.application.record.RecordStageUnlocked
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidProgressVersion
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import kotlin.test.assertEquals

@WebFluxTest(controllers = [RecordInvestigationEventController::class])
@Import(InvestigationEventExceptionHandler::class)
class RecordInvestigationEventControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RecordInvestigationEventsCommandHandler

    @Test
    fun `recording a stage unlocked event is answered with 204 and no body`() =
        runTest {
            post(UNLOCKED_REQUEST)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(listOf(UNLOCKED_COMMAND), USER_ID)
        }

    @Test
    fun `recording a stage solution revealed event is answered with 204 and no body`() =
        runTest {
            post(REVEALED_REQUEST)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(listOf(REVEALED_COMMAND), USER_ID)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation event failure is answered by the investigation event handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(listOf(UNLOCKED_COMMAND), USER_ID)).thenThrow(scenario.exception)

            post(UNLOCKED_REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every InvestigationEventException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(InvestigationEventException::class.sealedSubclasses.toSet(), covered)
    }

    @Test
    fun `a malformed body is answered with 400 INVALID_REQUEST`() {
        post("""{"type": """)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing type is answered with 400 INVALID_REQUEST`() {
        post("""{"stage": "1", "progressVersion": 3}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unknown type is answered with 400 INVALID_REQUEST`() {
        post("""{"type": "stage.exploded", "stage": "1", "progressVersion": 3}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing stage is answered with 400 INVALID_REQUEST`() {
        post("""{"type": "stage.unlocked", "progressVersion": 3}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing progressVersion is answered with 400 INVALID_REQUEST`() {
        post("""{"type": "stage.solutionRevealed", "stage": "1"}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a non numeric progressVersion is answered with 400 INVALID_REQUEST`() {
        post("""{"type": "stage.unlocked", "stage": "1", "progressVersion": "three"}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not json is answered with 415 INVALID_REQUEST`() {
        client.mutateWith(mockJwt().jwt { it.subject(USER_ID) })
            .post().uri(PATH)
            .contentType(MediaType.TEXT_PLAIN)
            .bodyValue(UNLOCKED_REQUEST)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(listOf(UNLOCKED_COMMAND), USER_ID)).thenThrow(IllegalStateException("database down"))

            post(UNLOCKED_REQUEST)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `the old unversioned path stays unauthorized with the open property on`() {
        client.post().uri("/api/investigations/$INVESTIGATION_ID/events")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(UNLOCKED_REQUEST)
            .exchange()
            .expectStatus().isUnauthorized
    }

    @Test
    fun `recording an event without a token is answered with 401 even with the open events property on`() {
        client.post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(UNLOCKED_REQUEST)
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post(body: String) =
        client.mutateWith(mockJwt().jwt { it.subject(USER_ID) })
            .post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    data class Scenario(
        val exception: InvestigationEventException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/events"
        private const val UNLOCKED_REQUEST = """{"type": "stage.unlocked", "stage": "2", "progressVersion": 3}"""
        private const val REVEALED_REQUEST = """{"type": "stage.solutionRevealed", "stage": "2", "progressVersion": 4}"""
        private val UNLOCKED_COMMAND = RecordStageUnlocked(INVESTIGATION_ID, "2", 3)
        private val REVEALED_COMMAND = RecordStageSolutionRevealed(INVESTIGATION_ID, "2", 4)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(
                    InvestigationNotFound(InvestigationIdMother.random()),
                    HttpStatus.NOT_FOUND,
                    "INVESTIGATION_NOT_FOUND",
                    "Investigation not found",
                ),
                Scenario(InvalidStageId("x"), HttpStatus.BAD_REQUEST, "INVALID_STAGE_ID", "Invalid stage id"),
                Scenario(InvalidProgressVersion(-1), HttpStatus.BAD_REQUEST, "INVALID_PROGRESS_VERSION", "Invalid progress version"),
                Scenario(InvalidSequenceNumber(-1), HttpStatus.BAD_REQUEST, "INVALID_SEQUENCE_NUMBER", "Invalid sequence number"),
                Scenario(InvalidPageSize(0), HttpStatus.BAD_REQUEST, "INVALID_PAGE_SIZE", "Invalid page size"),
                Scenario(
                    EventSequenceAlreadyRecorded(InvestigationIdMother.random(), SequenceNumberMother.random()),
                    HttpStatus.CONFLICT,
                    "EVENT_SEQUENCE_ALREADY_RECORDED",
                    "Event sequence is already recorded",
                ),
            )
    }
}
