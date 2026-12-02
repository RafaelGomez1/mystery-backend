package mystery.game.backend.investigation.members

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals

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
        val cookie = partCookieOf(created, investigationId)

        val again =
            owner.post().uri(path).cookie("part-$investigationId", cookie.value).exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
        assertNoPartCookie(again, investigationId)
        JSONAssert.assertEquals(
            FileLoaderForTest.load("members/responses/lead-registered.json", "investigationId" to investigationId),
            again.responseBody!!,
            JSONCompareMode.LENIENT,
        )
        assertEquals(leadId, JsonPath.read<String>(again.responseBody!!, "$.id"))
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
                    "caseId" to createCase(owner, ownerId),
                ),
            )
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
