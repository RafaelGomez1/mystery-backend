package mystery.game.backend.investigation.board.infrastructure.rest

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.application.add.AddNoteCommand
import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
import mystery.game.backend.investigation.board.domain.exception.BoardException
import mystery.game.backend.investigation.board.infrastructure.rest.add.AddBoardNoteController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import kotlin.test.assertEquals

@WebFluxTest(controllers = [AddBoardNoteController::class])
@Import(BoardExceptionHandler::class)
class BoardExceptionHandlerControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: AddNoteCommandHandler

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every board failure is answered by the board handler, not the global one`(scenario: BoardErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            client.mutateWith(jwtWithScopes(USER_ID, "board:add-note")).post().uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""{"noteId": "$NOTE_ID", "text": "A note"}""")
                .exchange()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "${scenario.code}", "error": "${scenario.error}"}""",
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `every BoardException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(BoardException::class.sealedSubclasses.toSet(), covered)
    }

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val NOTE_ID = "5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/board/notes"
        private val COMMAND = AddNoteCommand(INVESTIGATION_ID, USER_ID, NOTE_ID, "A note", null)

        @JvmStatic
        fun scenarios(): List<BoardErrorScenario> = BoardErrorScenarios.all()
    }
}
