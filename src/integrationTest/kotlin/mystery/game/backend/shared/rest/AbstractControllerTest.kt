package mystery.game.backend.shared.rest

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.WebExchangeDependencies
import mystery.game.backend.shared.security.FakeIdTokenConfiguration
import mystery.game.backend.shared.security.FakeIdTokenDecoder
import mystery.game.backend.shared.security.SecurityConfiguration
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.JwtMutator
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Import(SecurityConfiguration::class, GlobalExceptionHandler::class, WebExchangeDependencies::class, FakeIdTokenConfiguration::class)
abstract class AbstractControllerTest {
    @Autowired
    protected lateinit var client: WebTestClient

    @MockitoBean
    protected lateinit var clock: Clock

    @Autowired
    protected lateinit var idTokenDecoder: FakeIdTokenDecoder

    @BeforeEach
    fun stubClock() {
        idTokenDecoder.reset()
        Mockito.`when`(clock.now()).thenReturn(NOW)
    }

    protected fun jwtWithScopes(
        userId: String,
        vararg scopes: String,
    ): JwtMutator = mockJwt().jwt { it.subject(userId) }.authorities(scopes.map(::SimpleGrantedAuthority))

    protected fun assertPartCookie(
        setCookieHeaders: List<String>?,
        investigationId: String,
        token: String,
    ) {
        val header = assertNotNull(setCookieHeaders, "no Set-Cookie header").single()
        val attributes = header.split("; ").filterNot { it.startsWith("Expires=") }.toSet()

        assertEquals(
            setOf(
                "part-$investigationId=$token",
                "Path=/v1/api/investigations/$investigationId",
                "Max-Age=86400",
                "Secure",
                "HttpOnly",
                "SameSite=Lax",
            ),
            attributes,
        )
    }

    companion object {
        val NOW: OffsetDateTime = OffsetDateTime.parse("2026-11-29T10:00:00Z")
        const val NOW_JSON = "2026-11-29T10:00:00Z"
    }
}
