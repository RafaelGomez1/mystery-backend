package mystery.game.backend.cases.document.infrastructure.rest.delete

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommand
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommandHandler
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
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

@WebFluxTest(controllers = [DeleteDocumentController::class])
@Import(DocumentExceptionHandler::class, CatalogueCaseExceptionHandler::class)
class DeleteDocumentControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: DeleteDocumentCommandHandler

    @Test
    fun `a deleted document is answered with 204 and an empty body`() =
        runTest {
            delete("kind=character&targetId=$TARGET_ID")
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(DeleteDocumentCommand(CASE_ID, "character", TARGET_ID))
        }

    @Test
    fun `a cover is deleted without a target id`() =
        runTest {
            delete("kind=cover")
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COVER_COMMAND)
        }

    @Test
    fun `the intro is deleted without a target id`() =
        runTest {
            delete("kind=intro")
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(DeleteDocumentCommand(CASE_ID, "intro", null))
        }

    @ParameterizedTest
    @MethodSource("documentScenarios")
    fun `a document failure is answered by the document handler`(scenario: DocumentErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(scenario.exception)

            delete("kind=cover")
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an invalid catalogue case id is answered with 400`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(InvalidCatalogueCaseId(CASE_ID))

            delete("kind=cover")
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_CATALOGUE_CASE_ID", "Invalid catalogue case id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unknown catalogue case is answered with 404`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(CatalogueCaseNotFound(CatalogueCaseId.from(UUID.fromString(CASE_ID))))

            delete("kind=cover")
                .expectStatus().isNotFound
                .expectBody().json(errorJson("CATALOGUE_CASE_NOT_FOUND", "Catalogue case not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unknown target is answered with 404`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND))
                .thenThrow(DocumentTargetNotFound(CatalogueCaseId.from(UUID.fromString(CASE_ID)), "character"))

            delete("kind=cover")
                .expectStatus().isNotFound
                .expectBody().json(errorJson("DOCUMENT_TARGET_NOT_FOUND", "Document target not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a missing kind is answered with 400 INVALID_REQUEST and never reaches the handler`() {
        delete("targetId=$TARGET_ID")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COVER_COMMAND)).thenThrow(IllegalStateException("bucket down"))

            delete("kind=cover")
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun delete(query: String): WebTestClient.ResponseSpec = client.mutateWith(adminTokenWithScopes("documents:delete")).delete().uri("$PATH?$query").exchange()

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val CASE_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val TARGET_ID = "c1"
        private const val PATH = "/v1/api/catalogue/cases/$CASE_ID/documents"
        private val COVER_COMMAND = DeleteDocumentCommand(CASE_ID, "cover", null)

        @JvmStatic
        fun documentScenarios(): List<DocumentErrorScenario> =
            listOf(
                DocumentErrorScenarios.invalidDocumentKind,
                DocumentErrorScenarios.invalidDocumentTarget,
            )
    }
}
