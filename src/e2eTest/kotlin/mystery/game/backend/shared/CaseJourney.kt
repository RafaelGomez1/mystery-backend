package mystery.game.backend.shared

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient

data class CreatedCatalogueCase(
    val id: String,
    val caseReference: String,
)

fun createCatalogueCase(
    admin: WebTestClient,
    requestFile: String = "catalogue/requests/create-catalogue-case.json",
): CreatedCatalogueCase {
    val created =
        admin.post().uri("/v1/api/catalogue/cases")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load(requestFile))
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
    return CreatedCatalogueCase(JsonPath.read(created, "$.id"), JsonPath.read(created, "$.caseReference"))
}

fun publishCatalogueCase(
    admin: WebTestClient,
    catalogueCaseId: String,
) {
    admin.post().uri("/v1/api/catalogue/cases/$catalogueCaseId/publish")
        .exchange()
        .expectStatus().isNoContent
}

fun purchaseCase(
    client: WebTestClient,
    catalogueCaseId: String,
): String {
    val purchased =
        client.post().uri("/v1/api/catalogue/cases/$catalogueCaseId/purchase")
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
    return JsonPath.read(purchased, "$.id")
}

fun purchaseNewCase(
    admin: WebTestClient,
    owner: WebTestClient,
    requestFile: String = "catalogue/requests/create-catalogue-case.json",
): String {
    val catalogueCase = createCatalogueCase(admin, requestFile)
    publishCatalogueCase(admin, catalogueCase.id)
    return purchaseCase(owner, catalogueCase.id)
}
