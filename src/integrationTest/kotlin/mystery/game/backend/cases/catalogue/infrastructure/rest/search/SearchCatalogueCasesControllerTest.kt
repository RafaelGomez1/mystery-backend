package mystery.game.backend.cases.catalogue.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.mother.DocumentUrlMother
import mystery.game.backend.cases.catalogue.application.search.CatalogueCaseSummaryView
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQuery
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQueryHandler
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.cases.catalogue.mother.DifficultyMother
import mystery.game.backend.cases.catalogue.mother.PlayerCountMother
import mystery.game.backend.cases.catalogue.mother.PriceMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode

@WebFluxTest(controllers = [SearchCatalogueCasesController::class])
@Import(CatalogueCaseExceptionHandler::class)
class SearchCatalogueCasesControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchCatalogueCasesQueryHandler

    @Test
    fun `the live catalogue cases are answered with 200 and their summaries`() =
        runTest {
            Mockito.`when`(handler.handle(SearchCatalogueCasesQuery)).thenReturn(
                listOf(
                    CatalogueCaseSummaryView(
                        id = CatalogueCaseIdMother.of(FIRST_ID),
                        caseReference = CaseReferenceMother.of(FIRST_REFERENCE),
                        title = CaseTitleMother.of("The Manor"),
                        price = PriceMother.of(1999, "EUR"),
                        genre = GenreMother.of("MURDER"),
                        difficulty = DifficultyMother.of("MEDIUM"),
                        players = PlayerCountMother.of(2, 5),
                        duration = EstimatedDurationMother.of(90),
                        coverUrl = DocumentUrlMother.of(FIRST_COVER_URL),
                    ),
                    CatalogueCaseSummaryView(
                        id = CatalogueCaseIdMother.of(SECOND_ID),
                        caseReference = CaseReferenceMother.of(SECOND_REFERENCE),
                        title = CaseTitleMother.of("The Lighthouse"),
                        price = PriceMother.of(500, "USD"),
                        genre = GenreMother.of("THEFT"),
                        difficulty = DifficultyMother.of("HARD"),
                        players = PlayerCountMother.of(1, 4),
                        duration = EstimatedDurationMother.of(45),
                        coverUrl = DocumentUrlMother.of(SECOND_COVER_URL),
                    ),
                ),
            )

            get()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    [
                      {"id": "$FIRST_ID", "caseReference": "$FIRST_REFERENCE", "title": "The Manor", "price": {"amountMinor": 1999, "currency": "EUR"}, "genre": "MURDER", "difficulty": "MEDIUM", "players": {"min": 2, "max": 5}, "durationMinutes": 90, "coverUrl": "$FIRST_COVER_URL"},
                      {"id": "$SECOND_ID", "caseReference": "$SECOND_REFERENCE", "title": "The Lighthouse", "price": {"amountMinor": 500, "currency": "USD"}, "genre": "THEFT", "difficulty": "HARD", "players": {"min": 1, "max": 4}, "durationMinutes": 45, "coverUrl": "$SECOND_COVER_URL"}
                    ]
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a catalogue without live cases is answered with 200 and an empty list`() =
        runTest {
            Mockito.`when`(handler.handle(SearchCatalogueCasesQuery)).thenReturn(emptyList())

            get().expectStatus().isOk.expectBody().json("[]", JsonCompareMode.STRICT)
        }

    @Test
    fun `an admin token with the scope lists the live catalogue cases too`() =
        runTest {
            Mockito.`when`(handler.handle(SearchCatalogueCasesQuery)).thenReturn(
                listOf(
                    CatalogueCaseSummaryView(
                        id = CatalogueCaseIdMother.of(FIRST_ID),
                        caseReference = CaseReferenceMother.of(FIRST_REFERENCE),
                        title = CaseTitleMother.of("The Manor"),
                        price = PriceMother.of(1999, "EUR"),
                        genre = GenreMother.of("MURDER"),
                        difficulty = DifficultyMother.of("MEDIUM"),
                        players = PlayerCountMother.of(2, 5),
                        duration = EstimatedDurationMother.of(90),
                        coverUrl = DocumentUrlMother.of(FIRST_COVER_URL),
                    ),
                ),
            )

            client.mutateWith(adminTokenWithScopes(SCOPE)).get().uri(PATH).exchange()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """[{"id": "$FIRST_ID", "caseReference": "$FIRST_REFERENCE", "title": "The Manor", "price": {"amountMinor": 1999, "currency": "EUR"}, "genre": "MURDER", "difficulty": "MEDIUM", "players": {"min": 2, "max": 5}, "durationMinutes": 90, "coverUrl": "$FIRST_COVER_URL"}]""",
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `listing with an admin token without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(adminTokenWithScopes()).get().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(SearchCatalogueCasesQuery)).thenThrow(IllegalStateException("database down"))

            get()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `listing without a token is answered with 401 and the handler is not called`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `listing without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).get().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get() = client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).get().uri(PATH).exchange()

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    private companion object {
        const val PATH = "/v1/api/catalogue/cases"
        const val SCOPE = "catalogue:search"
        const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val FIRST_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val SECOND_ID = "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"
        const val FIRST_REFERENCE = "K7M2Q9XA"
        const val SECOND_REFERENCE = "B3N8T5ZP"
        const val FIRST_COVER_URL = "https://documents.test/K7M2Q9XA/cover/cover.png?X-Amz-Signature=aaa"
        const val SECOND_COVER_URL = "https://documents.test/B3N8T5ZP/cover/cover.png?X-Amz-Signature=bbb"
    }
}
