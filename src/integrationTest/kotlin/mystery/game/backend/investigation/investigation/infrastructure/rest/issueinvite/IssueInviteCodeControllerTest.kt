package mystery.game.backend.investigation.investigation.infrastructure.rest.issueinvite

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommand
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommandHandler
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeResult
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.investigation.mother.InviteCodeMother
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
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import java.time.OffsetDateTime

@WebFluxTest(controllers = [IssueInviteCodeController::class])
@Import(InvestigationExceptionHandler::class)
class IssueInviteCodeControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: IssueInviteCodeCommandHandler

    @Test
    fun `issuing an invite code is answered with 200 and the code with its expiry`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND))
                .thenReturn(
                    IssueInviteCodeResult(InviteCodeMother.of("payload.signature"), OffsetDateTime.parse("2026-11-29T10:10:00Z")),
                )

            post()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """{"code": "payload.signature", "expiresAt": "2026-11-29T10:10:00Z"}""",
                    JsonCompareMode.STRICT,
                )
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
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            post()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `issuing an invite code without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `issuing an invite code without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).post().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post() = client.mutateWith(jwtWithScopes(USER_ID, "investigations:issue-invite-code")).post().uri(PATH).exchange()

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/invite-code"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private val COMMAND = IssueInviteCodeCommand(INVESTIGATION_ID, USER_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val id = InvestigationIdMother.random()
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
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
            )
        }
    }
}
