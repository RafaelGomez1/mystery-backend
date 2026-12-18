package mystery.game.backend.investigation.investigation.infrastructure.rest.solve

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommand
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.shared.mother.CaseIdMother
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
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import kotlin.reflect.KClass
import kotlin.test.assertEquals

@WebFluxTest(controllers = [SolveInvestigationController::class])
@Import(InvestigationExceptionHandler::class)
class SolveInvestigationControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SolveInvestigationCommandHandler

    @Test
    fun `accusing a character is answered with 204 and no body`() =
        runTest {
            post(REQUEST)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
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
    fun `every failure this operation can raise has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(InvestigationException::class.sealedSubclasses.toSet() - NOT_RAISED, covered)
    }

    @Test
    fun `a malformed body is answered with 400 INVALID_REQUEST`() {
        post("""{"characterId": """)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing body is answered with 400 INVALID_REQUEST`() {
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH).contentType(MediaType.APPLICATION_JSON).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing characterId is answered with 400 INVALID_REQUEST`() {
        post("{}")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a characterId that is not a string is answered with 400 INVALID_REQUEST`() {
        post("""{"characterId": {"id": "ada"}}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not json is answered with 415 INVALID_REQUEST`() {
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH)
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
    fun `accusing a character without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `accusing a character without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `accusing a character with another scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, "investigations:abandon")).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isForbidden
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post(body: String): WebTestClient.ResponseSpec =
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/solve"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val SCOPE = "investigations:solve"
        private const val REQUEST = """{"characterId": "ada"}"""
        private val COMMAND = SolveInvestigationCommand(INVESTIGATION_ID, "ada", USER_ID)
        private val NOT_RAISED: Set<KClass<out InvestigationException>> =
            setOf(
                IntroNotFinished::class,
                InvestigationNotFinished::class,
                InvalidCaseId::class,
                InvalidStageId::class,
                InvalidHintId::class,
                InvalidDisplayCode::class,
                DisplayCodeGenerationExhausted::class,
                CaseWithoutStages::class,
                HintNotFound::class,
                HintOutOfOrder::class,
                StageNotCurrent::class,
                StageNotFound::class,
                SolutionNotRevealed::class,
                NoNextStage::class,
            )

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val id = InvestigationIdMother.random()
            val caseId = CaseIdMother.random()
            val stage = StageIdMother.random()
            val at = OffsetDateTime.parse("2026-11-29T08:00:00Z")
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidCharacterId(" "), HttpStatus.BAD_REQUEST, "INVALID_CHARACTER_ID", "Invalid character id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvestigationNotFound(id), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_FOUND", "Investigation not found"),
                Scenario(CaseNotOwned(caseId, UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(CharacterNotFound(CharacterIdMother.random()), HttpStatus.NOT_FOUND, "CHARACTER_NOT_FOUND", "Character not found"),
                Scenario(
                    CharacterAlreadyAccused(id, CharacterIdMother.random()),
                    HttpStatus.CONFLICT,
                    "CHARACTER_ALREADY_ACCUSED",
                    "The character was already accused",
                ),
                Scenario(
                    StageNotFinal(id, stage),
                    HttpStatus.CONFLICT,
                    "STAGE_NOT_FINAL",
                    "The current stage is not the final stage",
                ),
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
