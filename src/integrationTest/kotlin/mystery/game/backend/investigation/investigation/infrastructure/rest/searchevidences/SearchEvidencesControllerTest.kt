package mystery.game.backend.investigation.investigation.infrastructure.rest.searchevidences

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.searchevidences.EvidenceView
import mystery.game.backend.investigation.investigation.application.searchevidences.SearchEvidencesQuery
import mystery.game.backend.investigation.investigation.application.searchevidences.SearchEvidencesQueryHandler
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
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

@WebFluxTest(controllers = [SearchEvidencesController::class])
@Import(InvestigationExceptionHandler::class)
class SearchEvidencesControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchEvidencesQueryHandler

    @Test
    fun `the evidences are answered with 200 and the whole payload for every role of the seat`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(
                listOf(
                    EvidenceView(EVIDENCE_1, "Guest list", "s1", 1, "https://placeholder.test/evidences/$EVIDENCE_1"),
                    EvidenceView(EVIDENCE_2, "Brass key", "s2", 2, "https://placeholder.test/evidences/$EVIDENCE_2"),
                ),
            )

            ParticipantRole.entries.forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody().json(
                        """
                        [
                          {
                            "id": "$EVIDENCE_1",
                            "name": "Guest list",
                            "stageId": "s1",
                            "stageNumber": 1,
                            "documentUrl": "https://placeholder.test/evidences/$EVIDENCE_1"
                          },
                          {
                            "id": "$EVIDENCE_2",
                            "name": "Brass key",
                            "stageId": "s2",
                            "stageNumber": 2,
                            "documentUrl": "https://placeholder.test/evidences/$EVIDENCE_2"
                          }
                        ]
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `an investigation without evidences is answered with 200 and an empty list`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(emptyList())

            get(ParticipantRole.LEAD)
                .expectStatus().isOk
                .expectBody().json("[]", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(scenario.exception)

            get(ParticipantRole.LEAD)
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

            get(ParticipantRole.LEAD)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a seat of another investigation is answered with 500 without leaking its message and the handler is not called`() {
        seat(ParticipantRole.LEAD, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `listing without the seat cookie is answered with 401 and the handler is not called`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get(role: ParticipantRole) = seat(role).get().uri(PATH).exchange()

    private fun seat(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient =
        client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, CASE_ID, OWNER_ID, role)))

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
        private const val EVIDENCE_1 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"
        private const val EVIDENCE_2 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e03"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/evidences?seat=lead"
        private val QUERY = SearchEvidencesQuery(INVESTIGATION_ID, OWNER_ID)
        private val NOT_RAISED: Set<KClass<out InvestigationException>> =
            setOf(
                IntroNotFinished::class,
                InvestigationNotFinished::class,
                InvalidCharacterId::class,
                CharacterNotFound::class,
                CharacterAlreadyAccused::class,
                StageNotFinal::class,
                InvalidCaseId::class,
                InvalidStageId::class,
                InvalidHintId::class,
                InvalidDisplayCode::class,
                DisplayCodeGenerationExhausted::class,
                HintNotFound::class,
                HintOutOfOrder::class,
                StageNotCurrent::class,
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
            val caseId = CaseIdMother.random()
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(
                    InvestigationNotFound(InvestigationIdMother.random()),
                    HttpStatus.NOT_FOUND,
                    "INVESTIGATION_NOT_FOUND",
                    "Investigation not found",
                ),
                Scenario(CaseNotOwned(caseId, UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(StageNotFound(caseId, StageIdMother.random()), HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Stage not found"),
                Scenario(CaseWithoutStages(caseId), HttpStatus.UNPROCESSABLE_CONTENT, "CASE_WITHOUT_STAGES", "Case has no stages"),
            )
        }
    }
}
