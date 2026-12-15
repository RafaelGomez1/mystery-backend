package mystery.game.backend.cases.document.infrastructure.rest

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommand
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommandHandler
import mystery.game.backend.cases.document.application.store.StoreDocumentCommandHandler
import mystery.game.backend.cases.document.infrastructure.config.DocumentMultipartLimits
import mystery.game.backend.cases.document.infrastructure.rest.delete.DeleteDocumentController
import mystery.game.backend.cases.document.infrastructure.rest.store.StoreDocumentController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.WebTestClientConfigurer
import org.springframework.web.reactive.function.BodyInserters

@WebFluxTest(controllers = [StoreDocumentController::class, DeleteDocumentController::class])
@Import(DocumentExceptionHandler::class, CatalogueCaseExceptionHandler::class, DocumentMultipartLimits::class)
class DocumentRoutesSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var storeHandler: StoreDocumentCommandHandler

    @MockitoBean
    private lateinit var deleteHandler: DeleteDocumentCommandHandler

    @Test
    fun `an admin token with the scope stores a document`() {
        store(adminTokenWithScopes("documents:store")).expectStatus().isNoContent
    }

    @Test
    fun `an admin token with the scope deletes a document`() =
        runTest {
            delete(adminTokenWithScopes("documents:delete")).expectStatus().isNoContent

            Mockito.verify(deleteHandler).handle(DeleteDocumentCommand(CATALOGUE_CASE_ID, "cover", null))
        }

    @Test
    fun `storing a document without a token is unauthorized`() {
        store(null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        verifyNoHandlerCalled()
    }

    @Test
    fun `deleting a document without a token is unauthorized`() {
        delete(null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        verifyNoHandlerCalled()
    }

    @Test
    fun `an admin token without the scope of the operation is forbidden`() {
        store(adminTokenWithScopes("documents:delete")).expectStatus().isForbidden.expectBody().json(FORBIDDEN_JSON, JsonCompareMode.STRICT)
        delete(adminTokenWithScopes("documents:store")).expectStatus().isForbidden.expectBody().json(FORBIDDEN_JSON, JsonCompareMode.STRICT)

        verifyNoHandlerCalled()
    }

    @Test
    fun `a user token is forbidden even with the document permissions`() {
        val user = jwtWithScopes("auth0|someone", "documents:store", "documents:delete")

        store(user).expectStatus().isForbidden.expectBody().json(FORBIDDEN_JSON, JsonCompareMode.STRICT)
        delete(user).expectStatus().isForbidden.expectBody().json(FORBIDDEN_JSON, JsonCompareMode.STRICT)

        verifyNoHandlerCalled()
    }

    @Test
    fun `any other method on the documents route is unauthorized without a token`() {
        client.get().uri("$PATH?kind=cover").exchange().expectStatus().isUnauthorized
        client.put().uri("$PATH?kind=cover").exchange().expectStatus().isUnauthorized
    }

    private fun store(configurer: WebTestClientConfigurer?): WebTestClient.ResponseSpec {
        val body = MultipartBodyBuilder().apply { part("file", byteArrayOf(1, 2, 3)).filename("cover.png") }
        return authenticated(configurer).post().uri("$PATH?kind=cover")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(body.build()))
            .exchange()
    }

    private fun delete(configurer: WebTestClientConfigurer?): WebTestClient.ResponseSpec = authenticated(configurer).delete().uri("$PATH?kind=cover").exchange()

    private fun authenticated(configurer: WebTestClientConfigurer?): WebTestClient = configurer?.let { client.mutateWith(it) } ?: client

    private fun verifyNoHandlerCalled() = Mockito.verifyNoInteractions(storeHandler, deleteHandler)

    private companion object {
        const val CATALOGUE_CASE_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val PATH = "/v1/api/catalogue/cases/$CATALOGUE_CASE_ID/documents"
        const val UNAUTHORIZED_JSON = """{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}"""
        const val FORBIDDEN_JSON = """{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}"""
    }
}
