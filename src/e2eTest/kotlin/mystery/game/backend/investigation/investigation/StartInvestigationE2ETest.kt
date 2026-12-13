package mystery.game.backend.investigation.investigation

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
import kotlin.test.assertTrue

class StartInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `a signed-in client can start an investigation and gets the same one when starting it again`() {
        val userId = UUID.randomUUID().toString()
        val signedIn = clientAuthenticatedAs(userId)
        val caseId = purchaseNewCase(clientAuthenticatedAsAdmin(), signedIn)
        val request = FileLoaderForTest.load("investigation/requests/create-investigation.json", "caseId" to caseId)
        val expected =
            FileLoaderForTest.load("investigation/responses/investigation-created.json", "caseId" to caseId, "userId" to userId)

        val created = start(signedIn, request)

        JSONAssert.assertEquals(expected, created, JSONCompareMode.LENIENT)
        val id = UUID.fromString(JsonPath.read<String>(created, "$.id"))
        val displayCode = JsonPath.read<String>(created, "$.displayCode")
        assertTrue(Regex("""\d{8}""").matches(displayCode), "display code is not 8 digits: $displayCode")
        OffsetDateTime.parse(JsonPath.read<String>(created, "$.startedAt"))

        val repeated = start(signedIn, request)

        JSONAssert.assertEquals(expected, repeated, JSONCompareMode.LENIENT)
        assertEquals(id.toString(), JsonPath.read<String>(repeated, "$.id"))
        assertEquals(displayCode, JsonPath.read<String>(repeated, "$.displayCode"))
    }

    @Test
    fun `starting an investigation of a case the client does not own is not found`() {
        val ownerId = UUID.randomUUID().toString()
        val caseId = purchaseNewCase(clientAuthenticatedAsAdmin(), clientAuthenticatedAs(ownerId))
        val request = FileLoaderForTest.load("investigation/requests/create-investigation.json", "caseId" to caseId)

        clientAuthenticatedAs(UUID.randomUUID().toString()).post().uri("/v1/api/investigations")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isNotFound
    }

    private fun start(
        signedIn: WebTestClient,
        request: String,
    ): String =
        signedIn.post().uri("/v1/api/investigations")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
