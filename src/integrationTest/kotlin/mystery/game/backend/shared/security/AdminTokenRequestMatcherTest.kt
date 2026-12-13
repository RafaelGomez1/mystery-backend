package mystery.game.backend.shared.security

import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.PlainJWT
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.mock.http.server.reactive.MockServerHttpRequest
import org.springframework.mock.web.server.MockServerWebExchange
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdminTokenRequestMatcherTest {
    private val matcher = AdminTokenRequestMatcher(ADMIN_CLIENT_ID)

    @ParameterizedTest
    @MethodSource("adminRoutes")
    fun `an admin token on a catalogue case route is routed to the admin chain`(route: Route) =
        runTest {
            assertTrue(matches(route, "Bearer ${token(ADMIN_CLIENT_ID)}"))
        }

    @ParameterizedTest
    @MethodSource("adminRoutes")
    fun `a user token on a catalogue case route is not routed to the admin chain`(route: Route) =
        runTest {
            assertFalse(matches(route, "Bearer ${token(USER_CLIENT_ID)}"))
        }

    @ParameterizedTest
    @MethodSource("otherRoutes")
    fun `an admin token on any other route is not routed to the admin chain`(route: Route) =
        runTest {
            assertFalse(matches(route, "Bearer ${token(ADMIN_CLIENT_ID)}"))
        }

    @Test
    fun `a request without an Authorization header is not routed to the admin chain`() =
        runTest {
            assertFalse(matches(Route(HttpMethod.POST, CATALOGUE_CASES), null))
        }

    @Test
    fun `a token that is not a jwt is not routed to the admin chain`() =
        runTest {
            assertFalse(matches(Route(HttpMethod.POST, CATALOGUE_CASES), "Bearer not-a-jwt"))
        }

    @Test
    fun `a token without a client id is not routed to the admin chain`() =
        runTest {
            assertFalse(matches(Route(HttpMethod.POST, CATALOGUE_CASES), "Bearer ${PlainJWT(JWTClaimsSet.Builder().subject("someone").build()).serialize()}"))
        }

    @Test
    fun `an admin token in another scheme is not routed to the admin chain`() =
        runTest {
            assertFalse(matches(Route(HttpMethod.POST, CATALOGUE_CASES), "Basic ${token(ADMIN_CLIENT_ID)}"))
        }

    private suspend fun matches(
        route: Route,
        authorization: String?,
    ): Boolean {
        val request =
            MockServerHttpRequest.method(route.method, route.path)
                .apply { if (authorization != null) header(HttpHeaders.AUTHORIZATION, authorization) }
                .build()
        return matcher.matches(MockServerWebExchange.from(request)).awaitSingle().isMatch
    }

    private fun token(clientId: String): String =
        PlainJWT(JWTClaimsSet.Builder().subject("$clientId@clients").claim("azp", clientId).build()).serialize()

    data class Route(
        val method: HttpMethod,
        val path: String,
    )

    companion object {
        private const val ADMIN_CLIENT_ID = "dummy-admin-client-id"
        private const val USER_CLIENT_ID = "dummy-spa-client-id"
        private const val CATALOGUE_CASES = "/v1/api/catalogue/cases"
        private const val CATALOGUE_CASE = "$CATALOGUE_CASES/5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"

        @JvmStatic
        fun adminRoutes(): List<Route> =
            listOf(
                Route(HttpMethod.POST, CATALOGUE_CASES),
                Route(HttpMethod.GET, CATALOGUE_CASES),
                Route(HttpMethod.HEAD, CATALOGUE_CASES),
                Route(HttpMethod.POST, "$CATALOGUE_CASE/publish"),
                Route(HttpMethod.DELETE, CATALOGUE_CASE),
            )

        @JvmStatic
        fun otherRoutes(): List<Route> =
            listOf(
                Route(HttpMethod.POST, "/v1/api/catalogue/cases/5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40/purchase"),
                Route(HttpMethod.GET, "/v1/api/cases"),
                Route(HttpMethod.POST, "/v1/api/users"),
                Route(HttpMethod.POST, "/v1/api/investigations"),
                Route(HttpMethod.POST, "$CATALOGUE_CASE/documents"),
                Route(HttpMethod.DELETE, "$CATALOGUE_CASE/documents"),
                Route(HttpMethod.POST, "$CATALOGUE_CASES/"),
                Route(HttpMethod.PUT, CATALOGUE_CASE),
                Route(HttpMethod.GET, CATALOGUE_CASE),
            )
    }
}
