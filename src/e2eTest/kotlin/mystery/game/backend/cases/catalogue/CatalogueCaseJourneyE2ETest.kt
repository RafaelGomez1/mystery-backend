package mystery.game.backend.cases.catalogue

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.binaryEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.put
import com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCaseFromReference
import mystery.game.backend.shared.createCatalogueCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import mystery.game.backend.shared.publishCatalogueCase
import net.minidev.json.JSONArray
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.reactive.function.BodyInserters
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogueCaseJourneyE2ETest : AbstractE2ETest() {
    @Value("\${mystery.storage.bucket}")
    private lateinit var bucket: String

    @BeforeEach
    fun resetStorage() {
        storage.resetAll()
    }

    @Test
    fun `a case goes from the catalogue draft to a copy owned by a user`() {
        val admin = clientAuthenticatedAsAdmin()
        val userId = UUID.randomUUID().toString()
        val user = clientAuthenticatedAs(userId)

        val created =
            admin.post().uri("/v1/api/catalogue/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("catalogue/requests/create-catalogue-case.json"))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val catalogueCaseId = JsonPath.read<String>(created, "$.id")
        val caseReference = JsonPath.read<String>(created, "$.caseReference")
        UUID.fromString(catalogueCaseId)
        assertTrue(Regex("[A-Z0-9]{8}").matches(caseReference), "Unexpected case reference $caseReference")
        assertEquals(setOf("id", "caseReference"), JsonPath.read<Map<String, Any>>(created, "$").keys)

        assertEquals(0, listedCatalogue(admin, catalogueCaseId).size, "A draft must not be listed")

        storage.stubFor(put(urlPathMatching("/$bucket/$caseReference/.*")).willReturn(aResponse().withStatus(200)))
        val cover = byteArrayOf(1, 2, 3)
        client.post().uri("/v1/api/catalogue/cases/$catalogueCaseId/documents?kind=cover")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(MultipartBodyBuilder().apply { part("file", cover).filename("cover.png") }.build()))
            .exchange()
            .expectStatus().isNoContent
        storage.verify(
            1,
            putRequestedFor(urlPathEqualTo("/$bucket/$caseReference/cover/cover.png")).withRequestBody(binaryEqualTo(cover)),
        )

        admin.post().uri("/v1/api/catalogue/cases/$catalogueCaseId/publish").exchange().expectStatus().isNoContent

        val expectedListing =
            FileLoaderForTest.load("catalogue/responses/catalogue-cases-listed.json", "id" to catalogueCaseId, "caseReference" to caseReference)
        listOf(admin, user).forEach { caller ->
            val listing = listedCatalogue(caller, catalogueCaseId).toJSONString()
            JSONAssert.assertEquals(expectedListing, JsonPath.parse(listing).delete("$[*].coverUrl").jsonString(), JSONCompareMode.STRICT)
            assertSignedCover(JsonPath.read(listing, "$[0].coverUrl"), caseReference)
        }

        val found =
            user.get().uri("/v1/api/catalogue/cases/$catalogueCaseId")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load("catalogue/responses/catalogue-case-found.json", "id" to catalogueCaseId, "caseReference" to caseReference),
            JsonPath.parse(found).delete("$.coverUrl").jsonString(),
            JSONCompareMode.STRICT,
        )
        assertSignedCover(JsonPath.read(found, "$.coverUrl"), caseReference)

        val copy = createCaseFromReference(user, caseReference)
        UUID.fromString(copy)

        val repeated =
            user.post().uri("/v1/api/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("cases/requests/create-case.json", "caseReference" to caseReference))
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/case-created.json", "id" to copy), repeated, JSONCompareMode.STRICT)

        val listed =
            user.get().uri("/v1/api/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "cases/responses/cases-listed.json",
                "id" to copy,
                "caseReference" to caseReference,
                "catalogueCaseId" to catalogueCaseId,
            ),
            JsonPath.parse(listed).delete("$[*].coverUrl").delete("$[*].purchasedAt").jsonString(),
            JSONCompareMode.STRICT,
        )
        OffsetDateTime.parse(JsonPath.read<String>(listed, "$[0].purchasedAt"))
        assertSignedCover(JsonPath.read(listed, "$[0].coverUrl"), caseReference)
    }

    private fun assertSignedCover(
        coverUrl: String,
        caseReference: String,
    ) {
        assertTrue(coverUrl.contains("/$caseReference/cover/cover.png"), "Unexpected cover url $coverUrl")
        assertTrue(coverUrl.contains("X-Amz-Signature="), "Cover url carries no signature")
    }

    @Test
    fun `a published case is listed with its price and a draft is not`() {
        val admin = clientAuthenticatedAsAdmin()
        val user = clientAuthenticatedAs(UUID.randomUUID().toString())
        val published = createCatalogueCase(admin)
        val draft = createCatalogueCase(admin)
        publishCatalogueCase(admin, published.id)

        assertEquals(1, listedCatalogue(user, published.id).size)
        assertEquals(0, listedCatalogue(user, draft.id).size)
    }

    private fun listedCatalogue(
        caller: org.springframework.test.web.reactive.server.WebTestClient,
        catalogueCaseId: String,
    ): JSONArray {
        val listed =
            caller.get().uri("/v1/api/catalogue/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        return JsonPath.parse(listed).read("$[?(@.id == '$catalogueCaseId')]")
    }

    companion object {
        private val storage: WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply { start() }

        @JvmStatic
        @DynamicPropertySource
        fun storageEndpoint(registry: DynamicPropertyRegistry) {
            registry.add("mystery.storage.endpoint") { storage.baseUrl() }
        }
    }
}
