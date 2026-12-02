package mystery.game.backend.identity.user.infrastructure.rest.register

import kotlinx.coroutines.test.runTest
import mystery.game.backend.identity.user.application.register.RegisterUserCommand
import mystery.game.backend.identity.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.identity.user.application.register.RegisterUserResult
import mystery.game.backend.identity.user.domain.exception.InvalidUserId
import mystery.game.backend.identity.user.domain.exception.UserException
import mystery.game.backend.identity.user.infrastructure.rest.UserExceptionHandler
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import kotlin.test.assertEquals

@WebFluxTest(controllers = [RegisterUserController::class])
@Import(UserExceptionHandler::class)
class RegisterUserControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterUserCommandHandler

    @Test
    fun `a newly registered user is answered with 200 and the user id`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(RegisterUserResult.Registered(user()))

            authenticatedPost()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(USER_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `an already registered user is answered with 200 and the same body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(RegisterUserResult.AlreadyRegistered(user()))

            authenticatedPost()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(USER_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `an invalid user id is answered by the user handler`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(InvalidUserId(USER_ID))

            authenticatedPost()
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("INVALID_USER_ID", "Invalid user id"), JsonCompareMode.STRICT)
        }

    @Test
    fun `every UserException subclass has a controller scenario`() {
        assertEquals(UserException::class.sealedSubclasses.toSet(), setOf(InvalidUserId::class))
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            authenticatedPost()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(INTERNAL_ERROR_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `registering without a token is unauthorized`() {
        client.post().uri(PATH).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }

    private fun authenticatedPost(): WebTestClient.ResponseSpec =
        client.mutateWith(mockJwt().jwt { it.subject(USER_ID) })
            .post().uri(PATH)
            .exchange()

    private fun user() = UserMother.random(id = UserIdMother.of(USER_ID))

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    private companion object {
        const val PATH = "/v1/api/users"
        const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        val COMMAND = RegisterUserCommand(userId = USER_ID)
        const val USER_JSON = """{"id": "$USER_ID"}"""
        const val INTERNAL_ERROR_JSON = """{"timestamp": "$NOW_JSON", "code": "INTERNAL_SERVER_ERROR", "error": "Unexpected error"}"""
    }
}
