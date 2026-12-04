package mystery.game.backend.cases.cases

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
import java.util.UUID
import kotlin.test.assertEquals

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
        JSONAssert.assertEquals(
            FileLoaderForTest.load("cases/responses/cases-listed.json", "id" to id, "caseReference" to caseReference),
            listed,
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
            client.get().uri("/v1/api/cases/$caseId/characters?investigationId=$investigationId")
                .cookie("part-$investigationId", leadCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/characters-listed.json"), withSignedUrlsAsKeys(characters), JSONCompareMode.STRICT)
    }
}
