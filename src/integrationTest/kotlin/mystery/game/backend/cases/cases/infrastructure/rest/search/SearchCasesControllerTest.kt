package mystery.game.backend.cases.cases.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.search.CaseSummaryView
import mystery.game.backend.cases.cases.application.search.SearchCasesQuery
import mystery.game.backend.cases.cases.application.search.SearchCasesQueryHandler
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.infrastructure.rest.CaseExceptionHandler
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.cases.cases.mother.DocumentUrlMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import java.time.OffsetDateTime

@WebFluxTest(controllers = [SearchCasesController::class])
@Import(CaseExceptionHandler::class)
class SearchCasesControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchCasesQueryHandler

    @Test
    fun `the cases of the user are answered with 200 and their summaries`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(
                listOf(
                    CaseSummaryView(
                        id = CaseIdMother.of(FIRST_ID),
                        caseReference = CaseReferenceMother.of(FIRST_REFERENCE),
                        catalogueCaseId = CatalogueCaseIdMother.of(FIRST_CATALOGUE_CASE_ID),
                        title = CaseTitleMother.of("The Manor"),
                        genre = GenreMother.of("MURDER"),
                        duration = EstimatedDurationMother.of(90),
                        purchasedAt = OffsetDateTime.parse("2026-02-01T09:00:00Z"),
                        coverUrl = DocumentUrlMother.of(FIRST_COVER_URL),
                    ),
                    CaseSummaryView(
                        id = CaseIdMother.of(SECOND_ID),
                        caseReference = CaseReferenceMother.of(SECOND_REFERENCE),
                        catalogueCaseId = CatalogueCaseIdMother.of(SECOND_CATALOGUE_CASE_ID),
                        title = CaseTitleMother.of("The Lighthouse"),
                        genre = GenreMother.of("MISSING_PERSON"),
                        duration = EstimatedDurationMother.of(45),
                        purchasedAt = OffsetDateTime.parse("2026-01-01T09:00:00Z"),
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
                      {"id": "$FIRST_ID", "caseReference": "$FIRST_REFERENCE", "catalogueCaseId": "$FIRST_CATALOGUE_CASE_ID", "title": "The Manor", "genre": "MURDER", "durationMinutes": 90, "purchasedAt": "2026-02-01T09:00:00Z", "coverUrl": "$FIRST_COVER_URL"},
                      {"id": "$SECOND_ID", "caseReference": "$SECOND_REFERENCE", "catalogueCaseId": "$SECOND_CATALOGUE_CASE_ID", "title": "The Lighthouse", "genre": "MISSING_PERSON", "durationMinutes": 45, "purchasedAt": "2026-01-01T09:00:00Z", "coverUrl": "$SECOND_COVER_URL"}
                    ]
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a user without cases is answered with 200 and an empty list`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(emptyList())

            get().expectStatus().isOk.expectBody().json("[]", JsonCompareMode.STRICT)
        }

    @Test
    fun `an invalid user id is answered with 400 INVALID_USER_ID`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvalidUserId("x"))

            get().expectStatus().isBadRequest.expectBody().json(errorJson("INVALID_USER_ID", "Invalid user id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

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

    @Test
    fun `a HEAD request without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).head().uri(PATH).exchange().expectStatus().isForbidden

        Mockito.verifyNoInteractions(handler)
    }

    private fun get() = client.mutateWith(jwtWithScopes(USER_ID, "cases:search")).get().uri(PATH).exchange()

    private companion object {
        const val PATH = "/v1/api/cases"
        const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val FIRST_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val SECOND_ID = "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"
        const val FIRST_REFERENCE = "K7M2Q9XA"
        const val SECOND_REFERENCE = "B3N8T5ZP"
        const val FIRST_CATALOGUE_CASE_ID = "3c8e1f2a-5b6d-4e7f-8a9b-0c1d2e3f4a51"
        const val SECOND_CATALOGUE_CASE_ID = "7d2a4b6c-8e0f-4a1b-9c3d-5e7f9a1b3c62"
        const val FIRST_COVER_URL = "https://documents.test/K7M2Q9XA/cover/cover.png?X-Amz-Signature=aaa"
        const val SECOND_COVER_URL = "https://documents.test/B3N8T5ZP/cover/cover.png?X-Amz-Signature=bbb"
        val QUERY = SearchCasesQuery(ownerId = USER_ID)

        fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""
    }
}
