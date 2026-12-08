package mystery.game.backend.investigation.board.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQuery
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQueryHandler
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.infrastructure.rest.BoardExceptionHandler
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.CharacterNameMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.board.mother.NoteTextMother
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

@WebFluxTest(controllers = [SearchBoardNotesController::class])
@Import(BoardExceptionHandler::class)
class SearchBoardNotesControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchBoardNotesQueryHandler

    @Test
    fun `reading the board answers 200 with the general notes and the notes grouped by character, in order`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(board())

            display().get().uri(PATH).exchange()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "generalNotes": [
                        {"id": "$GENERAL_1", "text": "First general"},
                        {"id": "$GENERAL_2", "text": "Second general"}
                      ],
                      "characterNotes": [
                        {
                          "characterId": "bob",
                          "name": "Bob",
                          "notes": [
                            {"id": "$BOB_1", "text": "Bob was away"},
                            {"id": "$BOB_2", "text": "Bob had the key"}
                          ]
                        },
                        {
                          "characterId": "ada",
                          "name": "Ada",
                          "notes": [
                            {"id": "$ADA_1", "text": "Ada lied"}
                          ]
                        }
                      ]
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `an empty board answers 200 with two empty lists`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(BoardMother.open(InvestigationIdMother.of(INVESTIGATION_ID)))

            display().get().uri(PATH).exchange()
                .expectStatus().isOk
                .expectBody().json("""{"generalNotes": [], "characterNotes": []}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a path spelled in uppercase reaches the investigation of the seat`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(BoardMother.open(InvestigationIdMother.of(INVESTIGATION_ID)))

            display().get().uri(PATH.replace(INVESTIGATION_ID, INVESTIGATION_ID.uppercase())).exchange()
                .expectStatus().isOk
        }

    @Test
    fun `an invalid investigation id answers 400 INVALID_INVESTIGATION_ID`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvalidInvestigationId("x"))

            display().get().uri(PATH).exchange()
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_INVESTIGATION_ID", "Invalid investigation id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an investigation without a board answers 404 BOARD_NOT_FOUND`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(BoardNotFound(InvestigationIdMother.of(INVESTIGATION_ID)))

            display().get().uri(PATH).exchange()
                .expectStatus().isNotFound
                .expectBody().json(errorJson("BOARD_NOT_FOUND", "Board not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `reading the board without the seat cookie answers 401 UNAUTHORIZED`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a seat of another investigation answers 500 without leaking its message`() {
        seat(ParticipantRole.DISPLAY, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92").get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure answers 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            display().get().uri(PATH).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun board(): Board =
        BoardMother.random(
            InvestigationIdMother.of(INVESTIGATION_ID),
            listOf(
                note(BOB_1, NoteContentMother.character(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob"), NoteTextMother.of("Bob was away"))),
                note(GENERAL_1, NoteContentMother.general(NoteTextMother.of("First general"))),
                note(ADA_1, NoteContentMother.character(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"), NoteTextMother.of("Ada lied"))),
                note(BOB_2, NoteContentMother.character(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob"), NoteTextMother.of("Bob had the key"))),
                note(GENERAL_2, NoteContentMother.general(NoteTextMother.of("Second general"))),
            ),
        )

    private fun note(
        id: String,
        content: NoteContent,
    ) = BoardNoteMother.random(NoteIdMother.of(id), content)

    private fun display(): WebTestClient = seat(ParticipantRole.DISPLAY)

    private fun seat(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient = client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, SEAT_CASE_ID, SEAT_OWNER_ID, role)))

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    private companion object {
        const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        const val SEAT_CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        const val SEAT_OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/board?seat=display"
        const val GENERAL_1 = "11111111-1111-4111-8111-111111111111"
        const val GENERAL_2 = "22222222-2222-4222-8222-222222222222"
        const val BOB_1 = "33333333-3333-4333-8333-333333333333"
        const val BOB_2 = "44444444-4444-4444-8444-444444444444"
        const val ADA_1 = "55555555-5555-4555-8555-555555555555"
        val QUERY = SearchBoardNotesQuery(INVESTIGATION_ID)
    }
}
