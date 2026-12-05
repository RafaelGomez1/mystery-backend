package mystery.game.backend.investigation.investigation.infrastructure.rest.revealhint

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommand
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.investigation.investigation.domain.exception.AccusationAttemptsNotExhausted
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadySolved
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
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

@WebFluxTest(controllers = [RevealHintController::class])
@Import(InvestigationExceptionHandler::class)
class RevealHintControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RevealHintCommandHandler

    @Test
    fun `revealing a hint is answered with 204 and no body`() =
        runTest {
            post()
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every failure a hint reveal can raise has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        val notRaised =
            setOf(
                AccusationAttemptsNotExhausted::class,
                InvalidCharacterId::class,
                CharacterNotFound::class,
                StageNotFinal::class,
                InvalidCaseId::class,
                InvalidDisplayCode::class,
                DisplayCodeGenerationExhausted::class,
                CaseWithoutStages::class,
                SolutionNotRevealed::class,
                NoNextStage::class,
                StageNotFound::class,
            )
        assertEquals(InvestigationException::class.sealedSubclasses.toSet() - notRaised, covered)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            post()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `revealing a hint without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `revealing a hint without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).post().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `revealing a hint with another scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, "investigations:finish")).post().uri(PATH).exchange()
            .expectStatus().isForbidden

        Mockito.verifyNoInteractions(handler)
    }

    private fun post() = client.mutateWith(jwtWithScopes(USER_ID, "investigations:reveal-hint")).post().uri(PATH).exchange()

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val STAGE_ID = "3d6b8c1e-2f4a-4b7d-8e90-1a2b3c4d5e6f"
        private const val HINT_ID = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/stages/$STAGE_ID/hints/$HINT_ID/reveal"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private val COMMAND = RevealHintCommand(INVESTIGATION_ID, STAGE_ID, HINT_ID, USER_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val id = InvestigationIdMother.random()
            val caseId = CaseIdMother.random()
            val stage = StageIdMother.random()
            val hint = HintIdMother.random()
            val at = OffsetDateTime.parse("2026-11-29T08:00:00Z")
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidStageId("x"), HttpStatus.BAD_REQUEST, "INVALID_STAGE_ID", "Invalid stage id"),
                Scenario(InvalidHintId("x"), HttpStatus.BAD_REQUEST, "INVALID_HINT_ID", "Invalid hint id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvestigationNotFound(id), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_FOUND", "Investigation not found"),
                Scenario(CaseNotOwned(caseId, UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(HintNotFound(stage, hint), HttpStatus.NOT_FOUND, "HINT_NOT_FOUND", "Hint not found"),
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
                    InvestigationAlreadySolved(id),
                    HttpStatus.CONFLICT,
                    "INVESTIGATION_ALREADY_SOLVED",
                    "Investigation is already solved",
                ),
                Scenario(
                    HintOutOfOrder(id, hint),
                    HttpStatus.CONFLICT,
                    "HINT_OUT_OF_ORDER",
                    "The previous hint is not revealed yet",
                ),
                Scenario(StageNotCurrent(id, stage), HttpStatus.CONFLICT, "STAGE_NOT_CURRENT", "Stage is not the current stage"),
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
