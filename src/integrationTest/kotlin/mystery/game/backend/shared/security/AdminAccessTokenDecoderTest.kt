package mystery.game.backend.shared.security

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import java.time.Instant
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminAccessTokenDecoderTest {
    private val signingKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val otherKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private lateinit var decoder: ReactiveJwtDecoder

    @BeforeAll
    fun startServer() {
        server.start()
        server.stubFor(
            get(urlEqualTo("/jwks.json")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody(JWKSet(signingKey.toPublicJWK()).toString()),
            ),
        )
        decoder = buildAdminAccessTokenDecoder("${server.baseUrl()}/jwks.json", ISSUER, AUDIENCE, ADMIN_CLIENT_ID, USER_ID_CLAIM).decoder
    }

    @AfterAll
    fun stopServer() = server.stop()

    @Test
    fun `a client credentials token of the admin application is accepted without a user id claim`() =
        runTest {
            val jwt = decoder.decode(token()).awaitSingle()

            assertEquals("$ADMIN_CLIENT_ID@clients", jwt.subject)
        }

    @Test
    fun `a token issued to another client is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(authorizedParty = "dummy-spa-client-id"))
        }

    @Test
    fun `a token without a client id is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(authorizedParty = null))
        }

    @Test
    fun `a token without a grant type is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(grantType = null))
        }

    @Test
    fun `a token obtained with another grant is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(grantType = "password"))
        }

    @Test
    fun `a token from another issuer is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(issuer = "https://evil.example.test/"))
        }

    @Test
    fun `a token for another audience is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(audience = listOf("https://other.example.test")))
        }

    @Test
    fun `a token signed with another key is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(key = otherKey))
        }

    @Test
    fun `a token that carries the user id claim is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(userId = "7f1f1d2c-3a5e-4f43-8a52-9b6f4f2f0c11"))
        }

    @Test
    fun `a blank admin client id stops the decoder from being built`() {
        assertFailsWith<IllegalStateException> { buildAdminAccessTokenDecoder("${server.baseUrl()}/jwks.json", ISSUER, AUDIENCE, " ", USER_ID_CLAIM) }
    }

    @Test
    fun `an expired token is rejected`() =
        runTest {
            assertFailsWithBadJwt(token(expiresAt = Instant.now().minusSeconds(3600)))
        }

    private suspend fun assertFailsWithBadJwt(token: String) {
        assertFailsWith<BadJwtException> { decoder.decode(token).awaitSingle() }
    }

    private fun token(
        authorizedParty: String? = ADMIN_CLIENT_ID,
        grantType: String? = CLIENT_CREDENTIALS,
        issuer: String = ISSUER,
        audience: List<String> = listOf(AUDIENCE),
        expiresAt: Instant = Instant.now().plusSeconds(1800),
        key: RSAKey = signingKey,
        userId: String? = null,
    ): String {
        val claims =
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("$ADMIN_CLIENT_ID@clients")
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(expiresAt))
                .claim("scope", "catalogue:create catalogue:search")
                .apply { if (authorizedParty != null) claim("azp", authorizedParty) }
                .apply { if (grantType != null) claim("gty", grantType) }
                .apply { if (userId != null) claim(USER_ID_CLAIM, userId) }
                .build()
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        jwt.sign(RSASSASigner(key))
        return jwt.serialize()
    }

    private companion object {
        const val ISSUER = "https://dummy-tenant.example.test/"
        const val AUDIENCE = "https://api.dummy.example.test"
        const val ADMIN_CLIENT_ID = "dummy-admin-client-id"
        const val CLIENT_CREDENTIALS = "client-credentials"
        const val USER_ID_CLAIM = "https://dummy.example.test/user_id"
    }
}
