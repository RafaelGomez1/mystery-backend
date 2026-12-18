package mystery.game.backend.investigation.investigation.infrastructure.rest.findintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQuery
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQueryHandler
import mystery.game.backend.investigation.investigation.application.findintro.IntroPhaseView
import mystery.game.backend.investigation.investigation.application.findintro.IntroView
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient

@WebFluxTest(controllers = [FindIntroController::class])
@Import(InvestigationExceptionHandler::class)
class FindIntroControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: FindIntroQueryHandler

    @Test
    fun `a started intro answers 200 with the phase and the signed url`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(IntroView(IntroPhaseView.STARTED, "https://intro.test/ABCD1234/intro.mp4?signature=sig"))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """{"phase": "STARTED", "url": "https://intro.test/ABCD1234/intro.mp4?signature=sig"}""",
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `an intro not started answers 200 with the phase and no url`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(IntroView(IntroPhaseView.NOT_STARTED, null))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isOk
                .expectBody().json("""{"phase": "NOT_STARTED"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a finished intro answers 200 with the phase and no url`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(IntroView(IntroPhaseView.FINISHED, null))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isOk
                .expectBody().json("""{"phase": "FINISHED"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `an unknown investigation answers 404 INVESTIGATION_NOT_FOUND`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvestigationNotFound(InvestigationIdMother.of(INVESTIGATION_ID)))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isNotFound
                .expectBody().json(errorJson("INVESTIGATION_NOT_FOUND", "Investigation not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a rejected investigation id answers 400 INVALID_INVESTIGATION_ID`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvalidInvestigationId("x"))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_INVESTIGATION_ID", "Invalid investigation id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a rejected owner id answers 400 INVALID_USER_ID`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvalidUserId("x"))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_USER_ID", "Invalid user id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure answers 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a seat of another investigation answers 500 without leaking its message and the handler is not called`() {
        seat(ParticipantRole.DISPLAY, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `reading the intro without the seat cookie answers 401 UNAUTHORIZED`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get(role: ParticipantRole) = seat(role).get().uri(PATH).exchange()

    private fun seat(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient = client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, CASE_ID, OWNER_ID, role)))

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val MEMBER_ID = "0d2b6f1e-4c3a-4b5e-8f7a-1a9c3e5d7b21"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        private const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/intro?seat=display"
        private val QUERY = FindIntroQuery(INVESTIGATION_ID, OWNER_ID)
    }
}
