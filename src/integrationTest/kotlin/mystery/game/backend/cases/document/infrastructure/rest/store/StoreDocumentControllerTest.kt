package mystery.game.backend.cases.document.infrastructure.rest.store

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.document.application.store.StoreDocumentCommand
import mystery.game.backend.cases.document.application.store.StoreDocumentCommandHandler
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.DocumentException
import mystery.game.backend.cases.document.infrastructure.config.DocumentMultipartLimits
import mystery.game.backend.cases.document.infrastructure.rest.DocumentErrorScenario
import mystery.game.backend.cases.document.infrastructure.rest.DocumentErrorScenarios
import mystery.game.backend.cases.document.infrastructure.rest.DocumentExceptionHandler
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.web.reactive.function.BodyInserters
import java.util.UUID
import kotlin.test.assertEquals

@WebFluxTest(controllers = [StoreDocumentController::class])
@Import(DocumentExceptionHandler::class, CatalogueCaseExceptionHandler::class, DocumentMultipartLimits::class)
class StoreDocumentControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: StoreDocumentCommandHandler

    @Test
    fun `a stored document is answered with 204 and an empty body`() =
        runTest {
            val command = StoreDocumentCommand(CASE_ID, "character", TARGET_ID, CONTENT)

            upload(kind = "character", targetId = TARGET_ID, content = CONTENT)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(command)
        }

    @Test
    fun `a cover is stored without a target id`() =
        runTest {
            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(StoreDocumentCommand(CASE_ID, "cover", null, CONTENT))
        }

    @Test
    fun `an intro video is stored without a target id`() =
        runTest {
            upload(kind = "intro", targetId = null, content = CONTENT)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(StoreDocumentCommand(CASE_ID, "intro", null, CONTENT))
        }

    @Test
    fun `an intro of the video cap reaches the handler whole`() =
        runTest {
            val video = ByteArray(DocumentKind.VIDEO_MAX_BYTES) { it.toByte() }

            upload(kind = "intro", targetId = null, content = video)
                .expectStatus().isNoContent

            Mockito.verify(handler).handle(StoreDocumentCommand(CASE_ID, "intro", null, video))
        }

    @ParameterizedTest
    @MethodSource("documentScenarios")
    fun `an intro failure is answered by the document handler`(scenario: DocumentErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(INTRO_COMMAND)).thenThrow(scenario.exception)

            upload(kind = "intro", targetId = null, content = CONTENT)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an empty file reaches the handler as an empty content`() =
        runTest {
            upload(kind = "cover", targetId = null, content = ByteArray(0))
                .expectStatus().isNoContent

            Mockito.verify(handler).handle(StoreDocumentCommand(CASE_ID, "cover", null, ByteArray(0)))
        }

    @Test
    fun `a file of the largest cap reaches the handler whole`() =
        runTest {
            val recording = ByteArray(DocumentKind.RECORDING_MAX_BYTES) { it.toByte() }

            upload(kind = "phone", targetId = TARGET_ID, content = recording)
                .expectStatus().isNoContent

            Mockito.verify(handler).handle(StoreDocumentCommand(CASE_ID, "phone", TARGET_ID, recording))
        }

    @ParameterizedTest
    @MethodSource("documentScenarios")
    fun `a document failure is answered by the document handler`(scenario: DocumentErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(scenario.exception)

            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every DocumentException subclass has a controller scenario`() {
        val covered = documentScenarios().map { it.exception::class }.toSet()

        assertEquals(DocumentException::class.sealedSubclasses.toSet(), covered)
    }

    @Test
    fun `an invalid catalogue case id is answered with 400`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(InvalidCatalogueCaseId(CASE_ID))

            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_CATALOGUE_CASE_ID", "Invalid catalogue case id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unknown catalogue case is answered with 404`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(CatalogueCaseNotFound(CatalogueCaseId.from(UUID.fromString(CASE_ID))))

            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isNotFound
                .expectBody().json(errorJson("CATALOGUE_CASE_NOT_FOUND", "Catalogue case not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unknown target is answered with 404`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND))
                .thenThrow(DocumentTargetNotFound(CatalogueCaseId.from(UUID.fromString(CASE_ID)), "character"))

            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isNotFound
                .expectBody().json(errorJson("DOCUMENT_TARGET_NOT_FOUND", "Document target not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a missing kind is answered with 400 INVALID_REQUEST and never reaches the handler`() {
        post(PATH, fileOnly()).expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing file is answered with 400 INVALID_REQUEST and never reaches the handler`() {
        val body = MultipartBodyBuilder().apply { part("other", "value") }

        post("$PATH?kind=cover", body).expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not multipart is answered with 415 INVALID_REQUEST`() {
        client.mutateWith(adminTokenWithScopes("documents:store")).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"kind": "cover"}""")
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a file larger than the largest cap is answered with 413 INVALID_REQUEST and never reaches the handler`() {
        val tooBig = ByteArray(DocumentKind.VIDEO_MAX_BYTES + 1)

        upload(kind = "intro", targetId = null, content = tooBig)
            .expectStatus().isEqualTo(HttpStatus.CONTENT_TOO_LARGE)
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(IllegalStateException("bucket down"))

            upload(kind = "cover", targetId = null, content = CONTENT)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun upload(
        kind: String,
        targetId: String?,
        content: ByteArray,
    ): WebTestClient.ResponseSpec {
        val query = listOfNotNull("kind=$kind", targetId?.let { "targetId=$it" }).joinToString("&")
        return post("$PATH?$query", fileOnly(content))
    }

    private fun fileOnly(content: ByteArray = CONTENT) = MultipartBodyBuilder().apply { part("file", content).filename("document.bin") }

    private fun post(
        uri: String,
        body: MultipartBodyBuilder,
    ) = client.mutateWith(adminTokenWithScopes("documents:store")).post().uri(uri)
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(body.build()))
        .exchange()

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val CASE_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val TARGET_ID = "c1"
        private const val PATH = "/v1/api/catalogue/cases/$CASE_ID/documents"
        private val CONTENT = byteArrayOf(1, 2, 3, 4, 5)
        private val INTRO_COMMAND = StoreDocumentCommand(CASE_ID, "intro", null, CONTENT)
        private val COVER_COMMAND = StoreDocumentCommand(CASE_ID, "cover", null, CONTENT)

        @JvmStatic
        fun documentScenarios(): List<DocumentErrorScenario> = DocumentErrorScenarios.all()
    }
}
