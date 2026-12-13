package mystery.game.backend.investigation.board

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.investigation.members.partCookieOf
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.purchaseNewCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

class BoardNotesE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead writes, edits and removes notes and the display and the lead read the board with their cookies`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(owner, ownerId)
        val investigationId = JsonPath.read<String>(investigation, "$.id")
        val displayCode = JsonPath.read<String>(investigation, "$.displayCode")
        val boardPath = "/v1/api/investigations/$investigationId/board"
        val notesPath = "$boardPath/notes"
        val generalNoteId = UUID.randomUUID().toString()
        val characterNoteId = UUID.randomUUID().toString()
        val displayCookie = registerDisplay(investigationId, displayCode)
        val leadCookie = registerLead(owner, investigationId)

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/board-notes-empty.json"),
            readBoard(boardPath, investigationId, displayCookie, Seat.DISPLAY),
            JSONCompareMode.STRICT,
        )

        owner.post().uri(notesPath)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("investigation/requests/add-general-board-note.json", "noteId" to generalNoteId))
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        owner.post().uri(notesPath)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("investigation/requests/add-character-board-note.json", "noteId" to characterNoteId))
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "investigation/responses/board-notes-general-and-character.json",
                "generalNoteId" to generalNoteId,
                "characterNoteId" to characterNoteId,
            ),
            readBoard(boardPath, investigationId, displayCookie, Seat.DISPLAY),
            JSONCompareMode.STRICT,
        )

        owner.patch().uri("$notesPath/$generalNoteId")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("investigation/requests/edit-board-note.json"))
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        owner.delete().uri("$notesPath/$characterNoteId")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/board-notes-edited-and-removed.json", "generalNoteId" to generalNoteId),
            readBoard(boardPath, investigationId, displayCookie, Seat.DISPLAY),
            JSONCompareMode.STRICT,
        )

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/board-notes-edited-and-removed.json", "generalNoteId" to generalNoteId),
            readBoard(boardPath, investigationId, leadCookie, Seat.LEAD),
            JSONCompareMode.STRICT,
        )
    }

    private fun readBoard(
        path: String,
        investigationId: String,
        cookie: String,
        seat: Seat,
    ): String =
        client.get().uri("$path?seat=${seat.role}")
            .cookie(seat.cookieName(investigationId), cookie)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private fun registerDisplay(
        investigationId: String,
        displayCode: String,
    ): String {
        val result =
            client.post().uri("/v1/api/investigations/members/display")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-display.json", "displayCode" to displayCode))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        return partCookieOf(result, investigationId, Seat.DISPLAY).value
    }

    private fun registerLead(
        owner: WebTestClient,
        investigationId: String,
    ): String {
        val result =
            owner.post().uri("/v1/api/investigations/$investigationId/members/lead")
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        return partCookieOf(result, investigationId, Seat.LEAD).value
    }

    private fun startInvestigation(
        owner: WebTestClient,
        ownerId: String,
    ): String =
        owner.post().uri("/v1/api/investigations")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                FileLoaderForTest.load(
                    "investigation/requests/create-investigation.json",
                    "caseId" to purchaseNewCase(clientAuthenticatedAsAdmin(), owner),
                ),
            )
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
