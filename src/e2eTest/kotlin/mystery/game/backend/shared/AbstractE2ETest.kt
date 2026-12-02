package mystery.game.backend.shared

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
import mystery.game.backend.TestcontainersConfiguration
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant
import java.util.Date

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
abstract class AbstractE2ETest {
    @LocalServerPort
    private var port: Int = 0

    @Value("\${mystery.security.jwt.issuer}")
    private lateinit var issuer: String

    @Value("\${mystery.security.jwt.audience}")
    private lateinit var audience: String

    @Value("\${mystery.security.jwt.user-id-claim}")
    private lateinit var userIdClaim: String

    protected val client: WebTestClient by lazy {
        WebTestClient.bindToServer().baseUrl("http://localhost:$port").build()
    }

    protected fun clientAuthenticatedAs(userId: String): WebTestClient =
        client.mutate().defaultHeader("Authorization", "Bearer ${signedToken(userId)}").build()

    private fun signedToken(userId: String): String {
        val claims =
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("e2e|$userId")
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(Instant.now().plusSeconds(1800)))
                .claim(userIdClaim, userId)
                .build()
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.keyID).build(), claims)
        jwt.sign(RSASSASigner(signingKey))
        return jwt.serialize()
    }

    companion object {
        private val signingKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("e2e-key").generate()
        private val jwks: WireMockServer =
            WireMockServer(wireMockConfig().dynamicPort()).apply {
                start()
                stubFor(
                    get(urlEqualTo("/jwks.json")).willReturn(
                        aResponse().withHeader("Content-Type", "application/json").withBody(JWKSet(signingKey.toPublicJWK()).toString()),
                    ),
                )
            }

        @JvmStatic
        @DynamicPropertySource
        fun jwkSetUri(registry: DynamicPropertyRegistry) {
            registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri") { "${jwks.baseUrl()}/jwks.json" }
        }
    }
}
