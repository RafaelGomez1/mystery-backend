package mystery.game.backend.cases.cases.infrastructure.rest.purchase

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseCommand
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseCommandHandler
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseResult
import mystery.game.backend.cases.cases.domain.exception.CaseException
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.CatalogueCaseNotAvailable
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.infrastructure.rest.CaseExceptionHandler
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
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
import java.util.UUID
import kotlin.test.assertEquals

@WebFluxTest(controllers = [PurchaseCaseController::class])
@Import(CaseExceptionHandler::class)
class PurchaseCaseControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: PurchaseCaseCommandHandler

    @Test
    fun `a new purchase is answered with 201 and its id, the owner being the user of the token`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(PurchaseCaseResult.Purchased(CaseId.from(CASE_UUID)))

            purchase()
                .expectStatus().isCreated
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `an already purchased case is answered with 200 and the same body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(PurchaseCaseResult.AlreadyPurchased(CaseId.from(CASE_UUID)))

            purchase()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a case failure is answered by the case handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            purchase()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every CaseException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(CaseException::class.sealedSubclasses.toSet(), covered)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            purchase()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `purchasing without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `purchasing without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, "cases:create")).post().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun purchase(): WebTestClient.ResponseSpec =
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH).exchange()

    data class Scenario(
        val exception: CaseException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
        private const val PATH = "/v1/api/catalogue/cases/$CATALOGUE_CASE_ID/purchase"
        private const val SCOPE = "catalogue:purchase"
        private const val CASE_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private val CASE_UUID = UUID.fromString(CASE_ID)
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private val COMMAND = PurchaseCaseCommand(ownerId = USER_ID, catalogueCaseId = CATALOGUE_CASE_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvalidCaseId("x"), HttpStatus.BAD_REQUEST, "INVALID_CASE_ID", "Invalid case id"),
                Scenario(InvalidCatalogueCaseId("x"), HttpStatus.BAD_REQUEST, "INVALID_CATALOGUE_CASE_ID", "Invalid catalogue case id"),
                Scenario(InvalidCaseContent("title"), HttpStatus.BAD_REQUEST, "INVALID_CASE_CONTENT", "Invalid case content"),
                Scenario(CaseNotFound(CaseIdMother.of(CASE_ID)), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(
                    CatalogueCaseNotAvailable(CatalogueCaseIdMother.of(CATALOGUE_CASE_ID)),
                    HttpStatus.NOT_FOUND,
                    "CATALOGUE_CASE_NOT_FOUND",
                    "Catalogue case not found",
                ),
            )
    }
}
