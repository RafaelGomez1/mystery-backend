package mystery.game.backend.shared.security

import mystery.game.backend.identity.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.identity.user.infrastructure.rest.register.RegisterUserController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode

@WebFluxTest(controllers = [RegisterUserController::class])
class UnauthorizedResponseTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterUserCommandHandler

    @Test
    fun `a request without a token is answered with 401 and the error body`() {
        client.post().uri(PATH)
            .exchange()
            .expectStatus().isUnauthorized
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectHeader().valueEquals("WWW-Authenticate", "Bearer")
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
    }

    @Test
    fun `a request with a malformed token is answered with 401 and the error body`() {
        client.post().uri(PATH)
            .header("Authorization", "Bearer not-a-jwt")
            .exchange()
            .expectStatus().isUnauthorized
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
    }

    private companion object {
        const val PATH = "/v1/api/users"
        const val UNAUTHORIZED_JSON = """{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}"""
    }
}
