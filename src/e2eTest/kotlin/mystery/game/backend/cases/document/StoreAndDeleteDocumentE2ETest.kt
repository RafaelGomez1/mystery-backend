package mystery.game.backend.cases.document

import com.github.tomakehurst.wiremock.client.WireMock.binaryEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCatalogueCase
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.web.reactive.function.BodyInserters

class StoreAndDeleteDocumentE2ETest : AbstractE2ETest() {
    @Test
    fun `a client can store the cover, a character, an evidence and a phone document of a catalogue case then delete them as an admin`() {
        val admin = clientAuthenticatedAsAdmin()
        val created = createCatalogueCase(admin, "catalogue/requests/create-catalogue-case-with-document-targets.json")
        val catalogueCaseId = created.id
        val caseReference = created.caseReference
        val documents =
            listOf(
                Document("cover", null, "$caseReference/cover/cover.png", byteArrayOf(1, 2, 3)),
                Document("character", "c1", "$caseReference/characters/c1.png", byteArrayOf(4, 5, 6)),
                Document("evidence", EVIDENCE_ID, "$caseReference/evidences/$EVIDENCE_ID.png", byteArrayOf(7, 8, 9)),
                Document("phone", "p1", "$caseReference/phone/p1.mp3", byteArrayOf(10, 11, 12)),
            )

        documents.forEach { document ->
            admin.post().uri("/v1/api/catalogue/cases/$catalogueCaseId/documents?${document.query()}")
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
            admin.delete().uri("/v1/api/catalogue/cases/$catalogueCaseId/documents?${document.query()}")
                .exchange()
                .expectStatus().isNoContent
                .expectBody().isEmpty
        }

        documents.forEach { document ->
            storage.verify(1, deleteRequestedFor(urlPathEqualTo("/$bucket/${document.key}")))
        }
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
    }
}
