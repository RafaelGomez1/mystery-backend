package mystery.game.backend.cases.cases

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import java.util.UUID
import kotlin.test.assertEquals

class CreateCaseE2ETest : AbstractE2ETest() {
    @Test
    fun `a signed-in client can create a case, create it again safely and list it`() {
        val purchaseId = UUID.randomUUID().toString()
        val caseReference = UUID.randomUUID().toString()
        val request = FileLoaderForTest.load("cases/requests/create-case.json", "purchaseId" to purchaseId, "caseReference" to caseReference)
        val owner = clientAuthenticatedAs(UUID.randomUUID().toString())

        val created =
            owner.post().uri("/v1/api/cases")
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
            owner.post().uri("/v1/api/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/case-created.json", "id" to id), repeated, JSONCompareMode.STRICT)

        val listed =
            owner.get().uri("/v1/api/cases")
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
                "purchaseId" to UUID.randomUUID().toString(),
                "caseReference" to UUID.randomUUID().toString(),
            )
        clientAuthenticatedAs(UUID.randomUUID().toString()).post().uri("/v1/api/cases")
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
}
