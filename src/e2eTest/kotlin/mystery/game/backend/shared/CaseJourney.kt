package mystery.game.backend.shared

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

fun createCase(
    client: WebTestClient,
    ownerId: String,
    requestFile: String = "cases/requests/create-case.json",
): String {
    val created =
        client.post().uri("/v1/api/cases")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                FileLoaderForTest.load(
                    requestFile,
                    "ownerId" to ownerId,
                    "purchaseId" to UUID.randomUUID().toString(),
                    "caseReference" to UUID.randomUUID().toString(),
                ),
            )
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
    return JsonPath.read(created, "$.id")
}
