package mystery.game.backend.investigation.investigation.infrastructure.rest.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommand
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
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
import kotlin.test.assertEquals

@WebFluxTest(controllers = [CreateInvestigationController::class])
@Import(InvestigationExceptionHandler::class)
class CreateInvestigationControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: CreateInvestigationCommandHandler

    @Test
    fun `a created investigation is answered with 200 and the whole investigation`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(CreateInvestigationResult.Created(investigation()))

            post(REQUEST)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(INVESTIGATION_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `an existing investigation is answered with 200 and the same body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(CreateInvestigationResult.Existing(investigation()))

            post(REQUEST)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(INVESTIGATION_JSON, JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post(REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every InvestigationException subclass has a controller scenario`() {
        val coveredByRevealHint = setOf(InvalidStageId::class, InvalidHintId::class, StageNotFound::class, HintNotFound::class, HintOutOfOrder::class, StageNotCurrent::class)
        val coveredByStageOperations = setOf(SolutionNotRevealed::class, NoNextStage::class, IntroNotFinished::class)
        val coveredBySolve = setOf(InvalidCharacterId::class, CharacterNotFound::class, CharacterAlreadyAccused::class, StageNotFinal::class)
        val coveredByFindCulprit = setOf(InvestigationNotFinished::class)
        val covered =
            scenarios().map { it.exception::class }.toSet() + coveredByRevealHint + coveredByStageOperations + coveredBySolve + coveredByFindCulprit

        assertEquals(InvestigationException::class.sealedSubclasses.toSet(), covered)
    }

    @Test
    fun `a malformed body is answered with 400 INVALID_REQUEST`() {
        post("""{"caseId": """)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing caseId is answered with 400 INVALID_REQUEST`() {
        post("""{"other": "value"}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an empty body object is answered with 400 INVALID_REQUEST`() {
        post("{}")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not json is answered with 415 INVALID_REQUEST`() {
        client.mutateWith(jwtWithScopes(USER_ID, "investigations:create"))
            .post().uri(PATH)
            .contentType(MediaType.TEXT_PLAIN)
            .bodyValue(REQUEST)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            post(REQUEST)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `any other path stays unauthorized`() {
        client.get().uri("/v1/api/other").exchange().expectStatus().isUnauthorized
        client.post().uri("/v1/api/other").contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
    }

    @Test
    fun `creating without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `creating without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `the old unversioned path stays unauthorized`() {
        client.post().uri("/api/investigations").contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
    }

    private fun post(body: String) =
        client.mutateWith(jwtWithScopes(USER_ID, "investigations:create"))
            .post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    private fun investigation() =
        InvestigationMother.ongoing(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            userId = UserIdMother.of(USER_ID),
            displayCode = DisplayCodeMother.of("04817352"),
            startedAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
            since = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
            progress = ProgressMother.random().copy(currentStage = StageIdMother.of("1"), hintsUsed = HintCountMother.of(0)),
        )

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val PATH = "/v1/api/investigations"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val CASE_ID = "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val REQUEST = """{"caseId": "$CASE_ID"}"""
        private val COMMAND = CreateInvestigationCommand(caseId = CASE_ID, userId = USER_ID)

        private val INVESTIGATION_JSON =
            """
            {
              "id": "$INVESTIGATION_ID",
              "caseId": "$CASE_ID",
              "userId": "$USER_ID",
              "displayCode": "04817352",
              "status": "ONGOING",
              "startedAt": "2026-11-29T09:00:00Z",
              "progress": {"stage": "1", "hintsUsed": 0}
            }
            """.trimIndent()

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val id = InvestigationIdMother.random()
            val at = OffsetDateTime.parse("2026-11-29T08:00:00Z")
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidCaseId("x"), HttpStatus.BAD_REQUEST, "INVALID_CASE_ID", "Invalid case id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvalidStageId("x"), HttpStatus.BAD_REQUEST, "INVALID_STAGE_ID", "Invalid stage id"),
                Scenario(InvalidDisplayCode("x"), HttpStatus.BAD_REQUEST, "INVALID_DISPLAY_CODE", "Invalid display code"),
                Scenario(
                    DisplayCodeGenerationExhausted(5),
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "DISPLAY_CODE_GENERATION_EXHAUSTED",
                    "Could not generate a display code, retry later",
                ),
                Scenario(CaseNotOwned(CaseIdMother.random(), UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(CaseWithoutStages(CaseIdMother.random()), HttpStatus.UNPROCESSABLE_CONTENT, "CASE_WITHOUT_STAGES", "Case has no stages"),
                Scenario(InvestigationNotFound(id), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_FOUND", "Investigation not found"),
                Scenario(
                    InvestigationAlreadyCanceled(id),
                    HttpStatus.CONFLICT,
                    "INVESTIGATION_ALREADY_CANCELED",
                    "Investigation is already canceled",
                ),
                Scenario(
                    InvestigationAlreadyFinished(id),
                    HttpStatus.CONFLICT,
                    "INVESTIGATION_ALREADY_FINISHED",
                    "Investigation is already finished",
                ),
                Scenario(
                    TransitionDateBeforeCurrentStatus(id, at, at.plusHours(1)),
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "TRANSITION_DATE_BEFORE_CURRENT_STATUS",
                    "Transition date is before the current status date",
                ),
            )
        }
    }
}
