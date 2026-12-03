package mystery.game.backend.shared.security

import mystery.game.backend.user.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.user.user.infrastructure.rest.register.RegisterUserController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.assertTrue

@WebFluxTest(controllers = [RegisterUserController::class])
class CorsTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterUserCommandHandler

    @Test
    fun `a preflight from an allowed origin is answered without a token`() {
        preflight(ALLOWED_ORIGIN)
            .expectStatus().isOk
            .expectHeader().valueEquals("Access-Control-Allow-Origin", ALLOWED_ORIGIN)
            .expectHeader().valueEquals("Access-Control-Allow-Credentials", "true")
            .expectHeader().value("Access-Control-Allow-Headers") {
                assertTrue(it.contains("Authorization", ignoreCase = true))
                assertTrue(it.contains("X-Id-Token", ignoreCase = true))
            }
    }

    @Test
    fun `a preflight from another origin is rejected`() {
        preflight("http://evil.example.test")
            .expectStatus().isForbidden
            .expectHeader().doesNotExist("Access-Control-Allow-Origin")
    }

    @Test
    fun `a preflight for a patch from an allowed origin is answered`() {
        preflight(ALLOWED_ORIGIN, "PATCH")
            .expectStatus().isOk
            .expectHeader().value("Access-Control-Allow-Methods") { assertTrue(it.contains("PATCH")) }
    }

    private fun preflight(
        origin: String,
        method: String = "POST",
    ) =
        client.mutate().baseUrl("http://api.example.test").build()
            .options().uri("/v1/api/users")
            .header("Origin", origin)
            .header("Access-Control-Request-Method", method)
            .header("Access-Control-Request-Headers", "authorization, x-id-token")
            .exchange()

    private companion object {
        const val ALLOWED_ORIGIN = "http://allowed.example.test"
    }
}
