package mystery.game.backend.investigation.members

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.purchaseNewCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.EntityExchangeResult
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JoinInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `a detective joins with an invite code, the display joins with the display code, and the detective is then removed`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(owner, ownerId)
        val investigationId = JsonPath.read<String>(investigation, "$.id")
        val displayCode = JsonPath.read<String>(investigation, "$.displayCode")
        val leadCookie = registerLead(owner, investigationId)

        val invite = issueInviteCode(owner, investigationId)
        val inviteCode = JsonPath.read<String>(invite, "$.code")
        assertTrue(inviteCode.isNotBlank())
        OffsetDateTime.parse(JsonPath.read<String>(invite, "$.expiresAt"))

        val detectiveResult =
            post(
                "/v1/api/investigations/members/detective",
                FileLoaderForTest.load("members/requests/register-detective.json", "inviteCode" to inviteCode),
            )
        partCookieOf(detectiveResult, investigationId, Seat.DETECTIVE)
        val detective = detectiveResult.responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load("members/responses/detective-registered.json", "investigationId" to investigationId),
            detective,
            JSONCompareMode.LENIENT,
        )
        val detectiveId = UUID.fromString(JsonPath.read<String>(detective, "$.id")).toString()
        val detectiveName = JsonPath.read<String>(detective, "$.name")
        assertTrue(detectiveName.isNotBlank() && detectiveName.length <= 40, "unexpected name: $detectiveName")
        OffsetDateTime.parse(JsonPath.read<String>(detective, "$.registeredAt"))

        val displayResult =
            post(
                "/v1/api/investigations/members/display",
                FileLoaderForTest.load("members/requests/register-display.json", "displayCode" to displayCode),
            )
        partCookieOf(displayResult, investigationId, Seat.DISPLAY)
        val display = displayResult.responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load("members/responses/display-registered.json", "investigationId" to investigationId),
            display,
            JSONCompareMode.LENIENT,
        )
        val displayId = UUID.fromString(JsonPath.read<String>(display, "$.id")).toString()
        OffsetDateTime.parse(JsonPath.read<String>(display, "$.registeredAt"))

        val both = listMembers(investigationId, leadCookie)
        val leadId = JsonPath.read<String>(both, "$[0].id")
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "members/responses/display-and-detective-listed.json",
                "investigationId" to investigationId,
                "leadId" to leadId,
                "displayId" to displayId,
                "detectiveId" to detectiveId,
                "detectiveName" to detectiveName,
            ),
            both,
            JSONCompareMode.LENIENT,
        )
        assertEquals(3, JsonPath.read<List<Any>>(both, "$").size)

        owner.delete().uri("/v1/api/investigations/$investigationId/members/$detectiveId")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "members/responses/display-listed.json",
                "investigationId" to investigationId,
                "leadId" to leadId,
                "displayId" to displayId,
            ),
            listMembers(investigationId, leadCookie),
            JSONCompareMode.LENIENT,
        )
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

    private fun issueInviteCode(
        owner: WebTestClient,
        investigationId: String,
    ): String =
        owner.post().uri("/v1/api/investigations/$investigationId/invite-code")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private fun post(
        path: String,
        body: String,
    ): EntityExchangeResult<String> =
        client.post().uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()

    private fun listMembers(
        investigationId: String,
        leadCookie: String,
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId/members?seat=lead")
            .accept(MediaType.APPLICATION_JSON)
            .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
