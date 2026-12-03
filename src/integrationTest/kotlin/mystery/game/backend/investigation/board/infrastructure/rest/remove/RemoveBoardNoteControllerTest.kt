package mystery.game.backend.investigation.board.infrastructure.rest.remove

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommand
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommandHandler
import mystery.game.backend.investigation.board.infrastructure.rest.BoardErrorScenario
import mystery.game.backend.investigation.board.infrastructure.rest.BoardErrorScenarios
import mystery.game.backend.investigation.board.infrastructure.rest.BoardExceptionHandler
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

@WebFluxTest(controllers = [RemoveBoardNoteController::class])
@Import(BoardExceptionHandler::class)
class RemoveBoardNoteControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RemoveNoteCommandHandler

    @Test
    fun `removing a note is answered with 204 and no body`() =
        runTest {
            delete()
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a board failure is answered by the board handler`(scenario: BoardErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            delete()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            delete()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `removing a note without a token is answered with 401 and the handler is not called`() {
        client.delete().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `removing a note without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, "board:edit-note")).delete().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun delete(): WebTestClient.ResponseSpec = client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).delete().uri(PATH).exchange()

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val NOTE_ID = "5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/board/notes/$NOTE_ID"
        private const val SCOPE = "board:remove-note"
        private val COMMAND = RemoveNoteCommand(INVESTIGATION_ID, USER_ID, NOTE_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<BoardErrorScenario> =
            with(BoardErrorScenarios) {
                listOf(
                    invalidInvestigationId,
                    invalidUserId,
                    invalidNoteId,
                    investigationNotFound,
                    boardNotFound,
                    investigationNotActive,
                )
            }
    }
}
