package mystery.game.backend.investigation.members

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.purchaseNewCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class RegisterLeadE2ETest : AbstractE2ETest() {
    @Test
    fun `the owner registers the lead seat once per browser and gets it back with the cookie`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = JsonPath.read<String>(startInvestigation(owner, ownerId), "$.id")
        val path = "/v1/api/investigations/$investigationId/members/lead"

        val created = owner.post().uri(path).exchange().expectStatus().isCreated.expectBody(String::class.java).returnResult()
        val lead = created.responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load("members/responses/lead-registered.json", "investigationId" to investigationId),
            lead,
            JSONCompareMode.LENIENT,
        )
        val leadId = UUID.fromString(JsonPath.read<String>(lead, "$.id")).toString()
        OffsetDateTime.parse(JsonPath.read<String>(lead, "$.registeredAt"))
        val cookie = partCookieOf(created, investigationId, Seat.LEAD)

        val again =
            owner.post().uri(path).cookie(Seat.LEAD.cookieName(investigationId), cookie.value).exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
        assertNoPartCookie(again, investigationId, Seat.LEAD)
        JSONAssert.assertEquals(
            FileLoaderForTest.load("members/responses/lead-registered.json", "investigationId" to investigationId),
            again.responseBody!!,
            JSONCompareMode.LENIENT,
        )
        assertEquals(leadId, JsonPath.read<String>(again.responseBody!!, "$.id"))
    }

    @Test
    fun `a second browser without the cookie replaces the lead and the old seat stops working`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = JsonPath.read<String>(startInvestigation(owner, ownerId), "$.id")
        val path = "/v1/api/investigations/$investigationId/members/lead"
        val first = owner.post().uri(path).exchange().expectStatus().isCreated.expectBody(String::class.java).returnResult()
        val oldCookie = partCookieOf(first, investigationId, Seat.LEAD)

        val second = owner.post().uri(path).exchange().expectStatus().isCreated.expectBody(String::class.java).returnResult()
        val newCookie = partCookieOf(second, investigationId, Seat.LEAD)

        assertNotEquals(oldCookie.value, newCookie.value)
        assertNotEquals(JsonPath.read<String>(first.responseBody!!, "$.id"), JsonPath.read<String>(second.responseBody!!, "$.id"))
        val members =
            owner.get().uri("/v1/api/investigations/$investigationId/members?seat=lead")
                .accept(MediaType.APPLICATION_JSON)
                .cookie(Seat.LEAD.cookieName(investigationId), newCookie.value)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        assertEquals(listOf(JsonPath.read<String>(second.responseBody!!, "$.id")), JsonPath.read<List<String>>(members, "$[?(@.role == 'LEAD')].id"))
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
