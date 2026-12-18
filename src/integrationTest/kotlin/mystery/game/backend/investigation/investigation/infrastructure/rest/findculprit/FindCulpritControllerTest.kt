package mystery.game.backend.investigation.investigation.infrastructure.rest.findculprit

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.findculprit.CulpritReveal
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQuery
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQueryHandler
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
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
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.WalkthroughTextMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import kotlin.reflect.KClass
import kotlin.test.assertEquals

@WebFluxTest(controllers = [FindCulpritController::class])
@Import(InvestigationExceptionHandler::class)
class FindCulpritControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: FindCulpritQueryHandler

    @Test
    fun `reading the culprit answers 200 with the culprit and the walkthrough`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(
                CulpritReveal(
                    culprit = CharacterOutlineMother.random(CharacterIdMother.of("gardener"), CharacterNameMother.of("The gardener")),
                    walkthrough = WalkthroughTextMother.of("The gardener used the spare key"),
                ),
            )

            get()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "culprit": {"id": "gardener", "name": "The gardener"},
                      "walkthrough": "The gardener used the spare key"
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @ParameterizedTest
    @EnumSource(ParticipantRole::class)
    fun `every seat role reads the culprit and the walkthrough`(role: ParticipantRole) =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(
                CulpritReveal(
                    culprit = CharacterOutlineMother.random(CharacterIdMother.of("gardener"), CharacterNameMother.of("The gardener")),
                    walkthrough = WalkthroughTextMother.of("The gardener used the spare key"),
                ),
            )

            seat(role = role).get().uri(PATH.replace("seat=display", "seat=${role.name.lowercase()}")).exchange()
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "culprit": {"id": "gardener", "name": "The gardener"},
                      "walkthrough": "The gardener used the spare key"
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a path spelled in uppercase reaches the investigation of the seat`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY.copy(investigationId = INVESTIGATION_ID.uppercase()))).thenReturn(
                CulpritReveal(CharacterOutlineMother.random(), WalkthroughTextMother.random()),
            )

            seat().get().uri(PATH.replace(INVESTIGATION_ID, INVESTIGATION_ID.uppercase())).exchange()
                .expectStatus().isOk
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(scenario.exception)

            get()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every failure this operation can raise has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(InvestigationException::class.sealedSubclasses.toSet() - NOT_RAISED, covered)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            get()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a seat of another investigation is answered with 500 without leaking its message and the handler is not called`() {
        seat(investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `reading without the seat cookie is answered with 401 and the handler is not called`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get() = seat().get().uri(PATH).exchange()

    private fun seat(
        investigationId: String = INVESTIGATION_ID,
        role: ParticipantRole = ParticipantRole.DISPLAY,
    ): WebTestClient =
        client.mutateWith(
            mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, CASE_ID, OWNER_ID, role)),
        )

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val MEMBER_ID = "0d2b6f1e-4c3a-4b5e-8f7a-1a9c3e5d7b21"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        private const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/culprit?seat=display"
        private val QUERY = FindCulpritQuery(INVESTIGATION_ID, OWNER_ID)
        private val NOT_RAISED: Set<KClass<out InvestigationException>> =
            setOf(
                IntroNotFinished::class,
                InvalidCaseId::class,
                InvalidStageId::class,
                InvalidHintId::class,
                InvalidCharacterId::class,
                CharacterAlreadyAccused::class,
                InvalidDisplayCode::class,
                DisplayCodeGenerationExhausted::class,
                CaseWithoutStages::class,
                HintNotFound::class,
                HintOutOfOrder::class,
                StageNotCurrent::class,
                StageNotFinal::class,
                SolutionNotRevealed::class,
                NoNextStage::class,
                InvestigationAlreadyCanceled::class,
                InvestigationAlreadyFinished::class,
                TransitionDateBeforeCurrentStatus::class,
            )

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val investigationId = InvestigationIdMother.random()
            val caseId = CaseIdMother.random()
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvestigationNotFound(investigationId), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_FOUND", "Investigation not found"),
                Scenario(CaseNotOwned(caseId, UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(StageNotFound(caseId, StageIdMother.random()), HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Stage not found"),
                Scenario(CharacterNotFound(CharacterIdMother.random()), HttpStatus.NOT_FOUND, "CHARACTER_NOT_FOUND", "Character not found"),
                Scenario(
                    InvestigationNotFinished(investigationId),
                    HttpStatus.CONFLICT,
                    "INVESTIGATION_NOT_FINISHED",
                    "The investigation is not finished",
                ),
            )
        }
    }
}
