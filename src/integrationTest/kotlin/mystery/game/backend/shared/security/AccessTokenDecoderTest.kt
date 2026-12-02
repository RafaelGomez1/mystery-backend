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
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AccessTokenDecoderTest {
    private val signingKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val otherKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private lateinit var decoder: ReactiveJwtDecoder
    private lateinit var restrictedDecoder: ReactiveJwtDecoder

    @BeforeAll
    fun startServer() {
        server.start()
        server.stubFor(
            get(urlEqualTo("/jwks.json")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody(JWKSet(signingKey.toPublicJWK()).toString()),
            ),
        )
        decoder = buildAccessTokenDecoder("${server.baseUrl()}/jwks.json", ISSUER, AUDIENCE, USER_ID_CLAIM)
        restrictedDecoder = buildAccessTokenDecoder("${server.baseUrl()}/jwks.json", ISSUER, AUDIENCE, USER_ID_CLAIM, CLIENT_ID)
    }

    @AfterAll
    fun stopServer() = server.stop()

    @Test
    fun `a valid token is decoded and carries the user id claim`() =
        runTest {
            val userId = UUID.randomUUID().toString()

            val jwt = decoder.decode(token(userId = userId)).awaitSingle()

            assertEquals(userId, jwt.getClaimAsString(USER_ID_CLAIM))
        }

    @Test
    fun `a token whose audience is a list containing ours is accepted`() =
        runTest {
            decoder.decode(token(audience = listOf("https://other.example.test", AUDIENCE))).awaitSingle()
        }

    @Test
    fun `a token from another issuer is rejected`() =
        runTest {
            assertFailsWith<BadJwtException> { decoder.decode(token(issuer = "https://evil.example.test/")).awaitSingle() }
        }

    @Test
    fun `a token for another audience is rejected`() =
        runTest {
            assertFailsWith<BadJwtException> { decoder.decode(token(audience = listOf("https://other.example.test"))).awaitSingle() }
        }

    @Test
    fun `a token without the user id claim is rejected`() =
        runTest {
            assertFailsWith<BadJwtException> { decoder.decode(token(userId = null)).awaitSingle() }
        }

    @Test
    fun `a token whose user id is not a uuid is rejected`() =
        runTest {
            assertFailsWith<BadJwtException> { decoder.decode(token(userId = "not-a-uuid")).awaitSingle() }
        }

    @Test
    fun `an expired token is rejected`() =
        runTest {
            val expired = Instant.now().minusSeconds(3600)

            assertFailsWith<BadJwtException> { decoder.decode(token(expiresAt = expired)).awaitSingle() }
        }

    @Test
    fun `without an authorized party any client id is accepted`() =
        runTest {
            decoder.decode(token(authorizedParty = "another-client")).awaitSingle()
        }

    @Test
    fun `a token issued to the authorized party is accepted`() =
        runTest {
            restrictedDecoder.decode(token(authorizedParty = CLIENT_ID)).awaitSingle()
        }

    @Test
    fun `a token issued to another client is rejected when an authorized party is set`() =
        runTest {
            assertFailsWith<BadJwtException> { restrictedDecoder.decode(token(authorizedParty = "another-client")).awaitSingle() }
        }

    @Test
    fun `a token without a client id is rejected when an authorized party is set`() =
        runTest {
            assertFailsWith<BadJwtException> { restrictedDecoder.decode(token(authorizedParty = null)).awaitSingle() }
        }

    @Test
    fun `a token signed with another key is rejected`() =
        runTest {
            assertFailsWith<BadJwtException> { decoder.decode(token(key = otherKey)).awaitSingle() }
        }

    private fun token(
        userId: String? = UUID.randomUUID().toString(),
        issuer: String = ISSUER,
        audience: List<String> = listOf(AUDIENCE),
        expiresAt: Instant = Instant.now().plusSeconds(1800),
        key: RSAKey = signingKey,
        authorizedParty: String? = CLIENT_ID,
    ): String {
        val claims =
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("auth0|ignored")
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(expiresAt))
                .apply { if (userId != null) claim(USER_ID_CLAIM, userId) }
                .apply { if (authorizedParty != null) claim("azp", authorizedParty) }
                .build()
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        jwt.sign(RSASSASigner(key))
        return jwt.serialize()
    }

    private companion object {
        const val ISSUER = "https://dummy-tenant.example.test/"
        const val AUDIENCE = "https://api.dummy.example.test"
        const val USER_ID_CLAIM = "https://dummy.example.test/user_id"
        const val CLIENT_ID = "dummy-spa-client-id"
    }
}
