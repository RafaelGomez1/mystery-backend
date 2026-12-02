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
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.Instant
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IdTokenProfileExtractorTest {
    private val signingKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val otherKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private lateinit var extractor: IdTokenProfileExtractor

    @BeforeAll
    fun startServer() {
        server.start()
        server.stubFor(
            get(urlEqualTo("/jwks.json")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody(JWKSet(signingKey.toPublicJWK()).toString()),
            ),
        )
        extractor = IdTokenProfileExtractor(buildIdTokenDecoder("${server.baseUrl()}/jwks.json", ISSUER, ID_TOKEN_AUDIENCE))
    }

    @AfterAll
    fun stopServer() = server.stop()

    @Test
    fun `a valid ID token yields its given name, family name and email`() =
        runTest {
            val claims = extractor.extract(idToken(), SUBJECT)

            assertEquals(IdTokenClaims(givenName = "Ada", surname = "Lovelace", email = "ada@example.test"), claims)
        }

    @Test
    fun `an audience list containing the client id is accepted`() =
        runTest {
            extractor.extract(idToken(audience = listOf("another-client", ID_TOKEN_AUDIENCE)), SUBJECT)
        }

    @Test
    fun `blank or missing claims are null`() =
        runTest {
            val claims = extractor.extract(idToken(givenName = "  ", surname = null, email = ""), SUBJECT)

            assertEquals(IdTokenClaims(givenName = null, surname = null, email = null), claims)
        }

    @Test
    fun `claims that are not text are null`() =
        runTest {
            val claims = extractor.extract(idToken(extraClaims = mapOf("given_name" to 42)), SUBJECT)

            assertEquals(null, claims.givenName)
        }

    @Test
    fun `an email whose verified claim is the string true is kept`() =
        runTest {
            assertEquals("ada@example.test", extractor.extract(idToken(emailVerified = "true"), SUBJECT).email)
        }

    @Test
    fun `an unverified email is null while the names are kept`() =
        runTest {
            val claims = extractor.extract(idToken(emailVerified = false), SUBJECT)

            assertEquals(IdTokenClaims(givenName = "Ada", surname = "Lovelace", email = null), claims)
        }

    @Test
    fun `an email without a verified claim is null`() =
        runTest {
            assertEquals(null, extractor.extract(idToken(emailVerified = null), SUBJECT).email)
        }

    @Test
    fun `an email whose verified claim is neither true nor the string true is null`() =
        runTest {
            assertEquals(null, extractor.extract(idToken(emailVerified = "yes"), SUBJECT).email)
        }

    @Test
    fun `an expired ID token is rejected`() = assertRejected(idToken(expiresAt = Instant.now().minusSeconds(3600)))

    @Test
    fun `an ID token for another audience is rejected`() = assertRejected(idToken(audience = listOf("another-client")))

    @Test
    fun `an ID token from another issuer is rejected`() = assertRejected(idToken(issuer = "https://evil.example.test/"))

    @Test
    fun `an ID token signed with another key is rejected`() = assertRejected(idToken(key = otherKey))

    @Test
    fun `an ID token of a different user is rejected`() = assertRejected(idToken(subject = "auth0|someone-else"))

    @Test
    fun `an access token submitted as ID token is rejected`() = assertRejected(idToken(audience = listOf(ACCESS_TOKEN_AUDIENCE)))

    @Test
    fun `a blank token is rejected`() = assertRejected("   ")

    @Test
    fun `something that is not a token is rejected`() = assertRejected("not-a-jwt")

    @Test
    fun `the rejection never carries the token`() =
        runTest {
            val token = idToken(subject = "auth0|someone-else")

            val failure = assertFailsWith<InvalidIdTokenException> { extractor.extract(token, SUBJECT) }

            assertFalse(failure.message.orEmpty().contains(token))
        }

    private fun assertRejected(token: String) =
        runTest {
            assertFailsWith<InvalidIdTokenException> { extractor.extract(token, SUBJECT) }
        }

    private fun idToken(
        subject: String = SUBJECT,
        issuer: String = ISSUER,
        audience: List<String> = listOf(ID_TOKEN_AUDIENCE),
        expiresAt: Instant = Instant.now().plusSeconds(1800),
        key: RSAKey = signingKey,
        givenName: String? = "Ada",
        surname: String? = "Lovelace",
        email: String? = "ada@example.test",
        emailVerified: Any? = true,
        extraClaims: Map<String, Any> = emptyMap(),
    ): String {
        val claims =
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subject)
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(expiresAt))
                .apply { if (givenName != null) claim("given_name", givenName) }
                .apply { if (surname != null) claim("family_name", surname) }
                .apply { if (email != null) claim("email", email) }
                .apply { if (emailVerified != null) claim("email_verified", emailVerified) }
                .apply { extraClaims.forEach { (name, value) -> claim(name, value) } }
                .build()
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        jwt.sign(RSASSASigner(key))
        return jwt.serialize()
    }

    private companion object {
        const val ISSUER = "https://dummy-tenant.example.test/"
        const val ID_TOKEN_AUDIENCE = "dummy-spa-client-id"
        const val ACCESS_TOKEN_AUDIENCE = "https://api.dummy.example.test"
        const val SUBJECT = "auth0|ada"
    }
}
