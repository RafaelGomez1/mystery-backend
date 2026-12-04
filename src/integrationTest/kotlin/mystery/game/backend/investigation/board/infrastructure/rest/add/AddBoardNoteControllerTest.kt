package mystery.game.backend.investigation.board.infrastructure.rest.add

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.application.add.AddNoteCommand
import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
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

@WebFluxTest(controllers = [AddBoardNoteController::class])
@Import(BoardExceptionHandler::class)
class AddBoardNoteControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: AddNoteCommandHandler

    @Test
    fun `adding a general note is answered with 204 and no body, mapping no character`() =
        runTest {
            post("""{"noteId": "$NOTE_ID", "text": "The butler was nervous"}""")
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(AddNoteCommand(INVESTIGATION_ID, USER_ID, NOTE_ID, "The butler was nervous", null))
        }

    @Test
    fun `adding a character note is answered with 204 and no body, mapping the character id`() =
        runTest {
            post("""{"noteId": "$NOTE_ID", "text": "Lied about the key", "characterId": "ada"}""")
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(AddNoteCommand(INVESTIGATION_ID, USER_ID, NOTE_ID, "Lied about the key", "ada"))
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a board failure is answered by the board handler`(scenario: BoardErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post(REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `a malformed body is answered with 400 INVALID_REQUEST`() {
        post("""{"noteId": """)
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
    fun `a missing noteId is answered with 400 INVALID_REQUEST`() {
        post("""{"text": "A note"}""")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing text is answered with 400 INVALID_REQUEST`() {
        post("""{"noteId": "$NOTE_ID"}""")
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
    fun `adding a note without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `adding a note without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, "board:edit-note")).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(REQUEST)
            .exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post(body: String): WebTestClient.ResponseSpec =
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val NOTE_ID = "5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/board/notes"
        private const val SCOPE = "board:add-note"
        private const val REQUEST = """{"noteId": "$NOTE_ID", "text": "A note"}"""
        private val COMMAND = AddNoteCommand(INVESTIGATION_ID, USER_ID, NOTE_ID, "A note", null)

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
                    invalidNoteText,
                    invalidCharacterId,
                    investigationNotFound,
                    boardNotFound,
                    caseNotOwned,
                    characterNotInCase,
                    investigationNotActive,
                    boardFull,
                )
            }
    }
}
