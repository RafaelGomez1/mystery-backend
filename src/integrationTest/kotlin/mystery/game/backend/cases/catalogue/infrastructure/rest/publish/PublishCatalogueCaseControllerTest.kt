package mystery.game.backend.cases.catalogue.infrastructure.rest.publish

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommand
import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenario
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenarios
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.WebTestClientConfigurer

@WebFluxTest(controllers = [PublishCatalogueCaseController::class])
@Import(CatalogueCaseExceptionHandler::class)
class PublishCatalogueCaseControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: PublishCatalogueCaseCommandHandler

    @Test
    fun `a published catalogue case is answered with 204 and an empty body`() =
        runTest {
            call(adminTokenWithScopes(SCOPE), CATALOGUE_CASE_ID)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a catalogue case failure is answered by the catalogue case handler`(scenario: CatalogueCaseErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            call(adminTokenWithScopes(SCOPE), CATALOGUE_CASE_ID)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            call(adminTokenWithScopes(SCOPE), CATALOGUE_CASE_ID)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a request without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a request with an admin token the decoder does not accept is answered with 401 and the handler is not called`() {
        call(bearer(adminTokenDecoder.unacceptedToken(adminClientId)), CATALOGUE_CASE_ID)
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a request with a user token is answered with 403 even with the scope and the handler is not called`() {
        call(jwtWithScopes(USER_ID, SCOPE), CATALOGUE_CASE_ID)
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a request with an admin token without the scope is answered with 403 and the handler is not called`() {
        call(adminTokenWithScopes(), CATALOGUE_CASE_ID)
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun call(
        token: WebTestClientConfigurer,
        id: String,
    ): WebTestClient.ResponseSpec = client.mutateWith(token).post().uri(PATH_TEMPLATE, id).exchange()

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val SCOPE = "catalogue:publish"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
        private const val PATH_TEMPLATE = "/v1/api/catalogue/cases/{id}/publish"
        private const val PATH = "/v1/api/catalogue/cases/$CATALOGUE_CASE_ID/publish"
        private val COMMAND = PublishCatalogueCaseCommand(CATALOGUE_CASE_ID)

        @JvmStatic
        fun scenarios(): List<CatalogueCaseErrorScenario> =
            listOf(
                CatalogueCaseErrorScenarios.invalidCatalogueCaseId,
                CatalogueCaseErrorScenarios.catalogueCaseNotFound,
                CatalogueCaseErrorScenarios.introVideoNotStored,
            )
    }
}
