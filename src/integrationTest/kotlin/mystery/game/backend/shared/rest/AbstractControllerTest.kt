package mystery.game.backend.shared.rest

import mystery.game.backend.cases.catalogue.infrastructure.security.CatalogueAdminSecurityConfiguration
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.WebExchangeDependencies
import mystery.game.backend.shared.security.FakeAdminTokenConfiguration
import mystery.game.backend.shared.security.FakeAdminTokenDecoder
import mystery.game.backend.shared.security.FakeIdTokenConfiguration
import mystery.game.backend.shared.security.FakeIdTokenDecoder
import mystery.game.backend.shared.security.SecurityConfiguration
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.JwtMutator
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.WebTestClientConfigurer
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Import(
    SecurityConfiguration::class,
    CatalogueAdminSecurityConfiguration::class,
    GlobalExceptionHandler::class,
    WebExchangeDependencies::class,
    FakeIdTokenConfiguration::class,
    FakeAdminTokenConfiguration::class,
)
abstract class AbstractControllerTest {
    @Autowired
    protected lateinit var client: WebTestClient

    @MockitoBean
    protected lateinit var clock: Clock

    @Autowired
    protected lateinit var idTokenDecoder: FakeIdTokenDecoder

    @Autowired
    protected lateinit var adminTokenDecoder: FakeAdminTokenDecoder

    @Value("\${mystery.security.jwt.admin-client-id}")
    protected lateinit var adminClientId: String

    @BeforeEach
    fun stubClock() {
        idTokenDecoder.reset()
        adminTokenDecoder.reset()
        Mockito.`when`(clock.now()).thenReturn(NOW)
    }

    protected fun jwtWithScopes(
        userId: String,
        vararg scopes: String,
    ): JwtMutator = mockJwt().jwt { it.subject(userId) }.authorities(scopes.map(::SimpleGrantedAuthority))

    protected fun adminTokenWithScopes(vararg scopes: String): WebTestClientConfigurer = bearer(adminTokenDecoder.accept(adminClientId, *scopes))

    protected fun bearer(token: String): WebTestClientConfigurer =
        WebTestClientConfigurer { builder, _, _ -> builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer $token") }

    protected fun assertPartCookie(
        setCookieHeaders: List<String>?,
        investigationId: String,
        role: String,
        token: String,
    ) {
        val header = assertNotNull(setCookieHeaders, "no Set-Cookie header").single()
        val attributes = header.split("; ").filterNot { it.startsWith("Expires=") }.toSet()

        assertEquals(
            setOf(
                "part-$investigationId-$role=$token",
                "Path=/v1/api",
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
