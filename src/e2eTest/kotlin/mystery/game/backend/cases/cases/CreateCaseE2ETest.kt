package mystery.game.backend.cases.cases

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.idOf
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.investigation.events.startInvestigation
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import mystery.game.backend.shared.withSignedUrlsAsKeys
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import java.net.URI
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CreateCaseE2ETest : AbstractE2ETest() {
    @Test
    fun `a client can create a case without a token, create it again safely and its owner can list it`() {
        val ownerId = UUID.randomUUID().toString()
        val purchaseId = UUID.randomUUID().toString()
        val caseReference = UUID.randomUUID().toString()
        val request = FileLoaderForTest.load("cases/requests/create-case.json", "ownerId" to ownerId, "purchaseId" to purchaseId, "caseReference" to caseReference)

        val created =
            client.post().uri("/v1/api/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val id = JsonPath.read<String>(created, "$.id")
        UUID.fromString(id)
        assertEquals(setOf("id"), JsonPath.read<Map<String, Any>>(created, "$").keys)

        val repeated =
            client.post().uri("/v1/api/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/case-created.json", "id" to id), repeated, JSONCompareMode.STRICT)

        val listed =
            clientAuthenticatedAs(ownerId).get().uri("/v1/api/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val summaries = JsonPath.read<List<Map<String, Any>>>(listed, "$")
        assertTrue(summaries.isNotEmpty())
        summaries.forEach { assertTrue(it.containsKey("coverUrl"), "Case summary without coverUrl") }
        JsonPath.read<List<String>>(listed, "$[*].coverUrl").forEach { assertSignedCoverUrl(it, caseReference) }
        JSONAssert.assertEquals(
            FileLoaderForTest.load("cases/responses/cases-listed.json", "id" to id, "caseReference" to caseReference),
            JsonPath.parse(listed).delete("$[*].coverUrl").jsonString(),
            JSONCompareMode.STRICT,
        )
    }

    @Test
    fun `a client sees only its own cases`() {
        val request =
            FileLoaderForTest.load(
                "cases/requests/create-case.json",
                "ownerId" to UUID.randomUUID().toString(),
                "purchaseId" to UUID.randomUUID().toString(),
                "caseReference" to UUID.randomUUID().toString(),
            )
        client.post().uri("/v1/api/cases")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .exchange()
            .expectStatus().isCreated

        val listed =
            clientAuthenticatedAs(UUID.randomUUID().toString()).get().uri("/v1/api/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        assertEquals(0, JsonPath.read<List<Any>>(listed, "$").size)
    }

    @Test
    fun `a seat of an investigation can list the characters of its case with its cookie only`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(owner, ownerId)
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val leadCookie = registerLead(owner, investigationId)

        val characters =
            client.get().uri("/v1/api/cases/$caseId/characters?investigationId=$investigationId&seat=lead")
                .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/characters-listed.json"), withSignedUrlsAsKeys(characters), JSONCompareMode.STRICT)
    }

    private fun assertSignedCoverUrl(
        coverUrl: String,
        caseReference: String,
    ) {
        val uri = URI.create(coverUrl)
        assertTrue(uri.isAbsolute && uri.scheme in setOf("http", "https"), "Cover url is not an absolute http(s) url")
        assertTrue(uri.path.endsWith("/$caseReference/cover/cover.png"), "Unexpected cover url path: ${uri.path}")
        assertTrue(uri.query.orEmpty().contains("X-Amz-Signature="), "Cover url carries no signature")
    }
}
