package mystery.game.backend.cases.cases.infrastructure.rest.searchcharacters

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.characters.CharacterView
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQuery
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQueryHandler
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.infrastructure.rest.CaseExceptionHandler
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient

@WebFluxTest(controllers = [SearchCharactersController::class])
@Import(CaseExceptionHandler::class)
class SearchCharactersControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchCharactersQueryHandler

    @Test
    fun `the characters of the case are answered with 200, their id, name and image url`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(
                listOf(
                    CharacterView("ada", "Ada", "https://placeholder.test/ada.png"),
                    CharacterView("bob", "Bob", "https://placeholder.test/bob.png"),
                ),
            )

            ParticipantRole.entries.forEach { role ->
                get(role = role)
                    .expectStatus().isOk
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody().json(
                        """
                        [
                          {"id": "ada", "name": "Ada", "imageUrl": "https://placeholder.test/ada.png"},
                          {"id": "bob", "name": "Bob", "imageUrl": "https://placeholder.test/bob.png"}
                        ]
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `a case other than the one of the seat is handed to the handler with the seat case and answered with 404`() =
        runTest {
            val query = SearchCharactersQuery(caseId = OTHER_CASE_ID, seatCaseId = CASE_ID, ownerId = OWNER_ID)
            Mockito.`when`(handler.handle(query)).thenThrow(CaseNotFound(CaseIdMother.of(OTHER_CASE_ID)))

            seat().get().uri("/v1/api/cases/$OTHER_CASE_ID/characters?investigationId=$INVESTIGATION_ID&seat=lead").exchange()
                .expectStatus().isNotFound
                .expectBody().json(errorJson("CASE_NOT_FOUND", "Case not found"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an invalid case id is answered with 400 INVALID_CASE_ID`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(InvalidCaseId("x"))

            get().expectStatus().isBadRequest.expectBody().json(errorJson("INVALID_CASE_ID", "Invalid case id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a missing case is answered with 404 CASE_NOT_FOUND`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(CaseNotFound(CaseIdMother.of(CASE_ID)))

            get().expectStatus().isNotFound.expectBody().json(errorJson("CASE_NOT_FOUND", "Case not found"), JsonCompareMode.STRICT)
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
    fun `a request without the investigation is answered with 400 INVALID_REQUEST and the handler is not called`() {
        seat().get().uri(PATH).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `listing without a seat is answered with 401 and the handler is not called`() {
        client.get().uri(URI).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get(role: ParticipantRole = ParticipantRole.LEAD) = seat(role).get().uri(URI).exchange()

    private fun seat(role: ParticipantRole = ParticipantRole.LEAD): WebTestClient =
        client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, INVESTIGATION_ID, CASE_ID, OWNER_ID, role)))

    private companion object {
        const val MEMBER_ID = "0d2b6f1e-4c3a-4b5e-8f7a-1a9c3e5d7b21"
        const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        const val OTHER_CASE_ID = "8e4a2b6c-9d3f-4c1a-b7e5-1f0d6a3c9b82"
        const val PATH = "/v1/api/cases/$CASE_ID/characters"
        const val URI = "$PATH?investigationId=$INVESTIGATION_ID&seat=lead"
        val QUERY = SearchCharactersQuery(caseId = CASE_ID, seatCaseId = CASE_ID, ownerId = OWNER_ID)

        fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""
    }
}
