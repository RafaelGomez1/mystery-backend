package mystery.game.backend.cases.document.infrastructure.rest

import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommandHandler
import mystery.game.backend.cases.document.application.store.StoreDocumentCommandHandler
import mystery.game.backend.cases.document.infrastructure.config.DocumentMultipartLimits
import mystery.game.backend.cases.document.infrastructure.rest.delete.DeleteDocumentController
import mystery.game.backend.cases.document.infrastructure.rest.store.StoreDocumentController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.web.reactive.function.BodyInserters

@WebFluxTest(controllers = [StoreDocumentController::class, DeleteDocumentController::class])
@Import(DocumentExceptionHandler::class, CatalogueCaseExceptionHandler::class, DocumentMultipartLimits::class)
class DocumentRoutesSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var storeHandler: StoreDocumentCommandHandler

    @MockitoBean
    private lateinit var deleteHandler: DeleteDocumentCommandHandler

    @Test
    fun `storing a document answers without an Authorization header`() {
        val body = MultipartBodyBuilder().apply { part("file", byteArrayOf(1, 2, 3)).filename("cover.png") }

        client.post().uri("$PATH?kind=cover")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(body.build()))
            .exchange()
            .expectStatus().isNoContent
    }

    @Test
    fun `deleting a document answers without an Authorization header`() {
        client.delete().uri("$PATH?kind=cover").exchange().expectStatus().isNoContent
    }

    @Test
    fun `any other method on the documents route still needs a token`() {
        client.get().uri("$PATH?kind=cover").exchange().expectStatus().isUnauthorized
        client.put().uri("$PATH?kind=cover").exchange().expectStatus().isUnauthorized
    }

    private companion object {
        const val PATH = "/v1/api/catalogue/cases/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/documents"
    }
}
