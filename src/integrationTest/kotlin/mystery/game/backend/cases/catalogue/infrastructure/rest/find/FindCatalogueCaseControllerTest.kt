package mystery.game.backend.cases.catalogue.infrastructure.rest.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.mother.DocumentUrlMother
import mystery.game.backend.cases.catalogue.application.find.CatalogueCaseDetailView
import mystery.game.backend.cases.catalogue.application.find.FindCatalogueCaseQuery
import mystery.game.backend.cases.catalogue.application.find.FindCatalogueCaseQueryHandler
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenario
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenarios
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.cases.catalogue.mother.DifficultyMother
import mystery.game.backend.cases.catalogue.mother.PlayerCountMother
import mystery.game.backend.cases.catalogue.mother.PriceMother
import mystery.game.backend.cases.catalogue.mother.SynopsisMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.JwtMutator
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient

@WebFluxTest(controllers = [FindCatalogueCaseController::class])
@Import(CatalogueCaseExceptionHandler::class)
class FindCatalogueCaseControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: FindCatalogueCaseQueryHandler

    @Test
    fun `a live catalogue case is answered with 200 and its public sheet`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(VIEW)

            call(jwtWithScopes(USER_ID, SCOPE))
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "id": "$CATALOGUE_CASE_ID",
                      "caseReference": "$REFERENCE",
                      "title": "The Manor",
                      "price": {"amountMinor": 1999, "currency": "EUR"},
                      "genre": "MURDER",
                      "difficulty": "MEDIUM",
                      "players": {"min": 2, "max": 5},
                      "durationMinutes": 90,
                      "synopsis": "A body in the library",
                      "coverUrl": "$COVER_URL"
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a catalogue case failure is answered by the catalogue case handler`(scenario: CatalogueCaseErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(scenario.exception)

            call(jwtWithScopes(USER_ID, SCOPE))
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            call(jwtWithScopes(USER_ID, SCOPE))
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a request without a token is answered with 401 and the handler is not called`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a request without the scope is answered with 403 and the handler is not called`() {
        call(jwtWithScopes(USER_ID))
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun call(token: JwtMutator): WebTestClient.ResponseSpec = client.mutateWith(token).get().uri(PATH).exchange()

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val SCOPE = "catalogue:find"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
        private const val REFERENCE = "K7M2Q9XA"
        private const val COVER_URL = "https://documents.test/K7M2Q9XA/cover/cover.png?X-Amz-Signature=aaa"
        private const val PATH = "/v1/api/catalogue/cases/$CATALOGUE_CASE_ID"
        private val QUERY = FindCatalogueCaseQuery(CATALOGUE_CASE_ID)
        private val VIEW =
            CatalogueCaseDetailView(
                id = CatalogueCaseIdMother.of(CATALOGUE_CASE_ID),
                caseReference = CaseReferenceMother.of(REFERENCE),
                title = CaseTitleMother.of("The Manor"),
                price = PriceMother.of(1999, "EUR"),
                genre = GenreMother.of("MURDER"),
                difficulty = DifficultyMother.of("MEDIUM"),
                players = PlayerCountMother.of(2, 5),
                duration = EstimatedDurationMother.of(90),
                synopsis = SynopsisMother.of("A body in the library"),
                coverUrl = DocumentUrlMother.of(COVER_URL),
            )

        @JvmStatic
        fun scenarios(): List<CatalogueCaseErrorScenario> =
            listOf(CatalogueCaseErrorScenarios.invalidCatalogueCaseId, CatalogueCaseErrorScenarios.catalogueCaseNotFound)
    }
}
