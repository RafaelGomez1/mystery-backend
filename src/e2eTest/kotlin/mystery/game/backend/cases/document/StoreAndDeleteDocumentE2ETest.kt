package mystery.game.backend.cases.document

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.binaryEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.delete
import com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.put
import com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.reactive.function.BodyInserters
import java.util.UUID

class StoreAndDeleteDocumentE2ETest : AbstractE2ETest() {
    @Value("\${mystery.storage.bucket}")
    private lateinit var bucket: String

    @BeforeEach
    fun resetStorage() {
        storage.resetAll()
    }

    @Test
    fun `a client can store the cover, a character, an evidence and a phone document of a case then delete them, without a token`() {
        val caseReference = UUID.randomUUID().toString()
        val caseId = createCase(caseReference)
        storage.stubFor(put(urlPathMatching("/$bucket/$caseReference/.*")).willReturn(aResponse().withStatus(200)))
        storage.stubFor(delete(urlPathMatching("/$bucket/$caseReference/.*")).willReturn(aResponse().withStatus(204)))
        val documents =
            listOf(
                Document("cover", null, "$caseReference/cover/cover.png", byteArrayOf(1, 2, 3)),
                Document("character", "c1", "$caseReference/characters/c1.png", byteArrayOf(4, 5, 6)),
                Document("evidence", EVIDENCE_ID, "$caseReference/evidences/$EVIDENCE_ID.png", byteArrayOf(7, 8, 9)),
                Document("phone", "p1", "$caseReference/phone/p1.mp3", byteArrayOf(10, 11, 12)),
            )

        documents.forEach { document ->
            client.post().uri("/v1/api/cases/$caseId/documents?${document.query()}")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(fileOf(document.content).build()))
                .exchange()
                .expectStatus().isNoContent
                .expectBody().isEmpty
        }

        documents.forEach { document ->
            storage.verify(
                1,
                putRequestedFor(urlPathEqualTo("/$bucket/${document.key}")).withRequestBody(binaryEqualTo(document.content)),
            )
        }

        documents.forEach { document ->
            client.delete().uri("/v1/api/cases/$caseId/documents?${document.query()}")
                .exchange()
                .expectStatus().isNoContent
                .expectBody().isEmpty
        }

        documents.forEach { document ->
            storage.verify(1, deleteRequestedFor(urlPathEqualTo("/$bucket/${document.key}")))
        }
    }

    private fun createCase(caseReference: String): String {
        val request =
            FileLoaderForTest.load(
                "cases/requests/create-case-with-document-targets.json",
                "ownerId" to UUID.randomUUID().toString(),
                "purchaseId" to UUID.randomUUID().toString(),
                "caseReference" to caseReference,
            )
        val created =
            client.post().uri("/v1/api/cases")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        return JsonPath.read(created, "$.id")
    }

    private fun fileOf(content: ByteArray) = MultipartBodyBuilder().apply { part("file", content).filename("document.bin") }

    private data class Document(
        val kind: String,
        val targetId: String?,
        val key: String,
        val content: ByteArray,
    ) {
        fun query(): String = listOfNotNull("kind=$kind", targetId?.let { "targetId=$it" }).joinToString("&")
    }

    companion object {
        private const val EVIDENCE_ID = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"
        private val storage: WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply { start() }

        @JvmStatic
        @DynamicPropertySource
        fun storageEndpoint(registry: DynamicPropertyRegistry) {
            registry.add("mystery.storage.endpoint") { storage.baseUrl() }
        }
    }
}
