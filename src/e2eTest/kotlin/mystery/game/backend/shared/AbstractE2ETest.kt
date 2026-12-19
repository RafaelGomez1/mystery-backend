package mystery.game.backend.shared

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.delete
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.head
import com.github.tomakehurst.wiremock.client.WireMock.put
import com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching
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
import org.junit.jupiter.api.BeforeEach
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

    @Value("\${mystery.security.jwt.id-token-audience}")
    private lateinit var idTokenAudience: String

    @Value("\${mystery.security.jwt.admin-client-id}")
    private lateinit var adminClientId: String

    @Value("\${mystery.storage.bucket}")
    protected lateinit var bucket: String

    protected val storage: WireMockServer get() = Companion.storage

    @BeforeEach
    fun stubStorage() {
        storage.resetAll()
        storage.stubFor(put(urlPathMatching("/$bucket/.*")).willReturn(aResponse().withStatus(200)))
        storage.stubFor(delete(urlPathMatching("/$bucket/.*")).willReturn(aResponse().withStatus(204)))
        storage.stubFor(head(urlPathMatching("/$bucket/[A-Z0-9]{8}/intro/intro.mp4")).willReturn(aResponse().withStatus(200)))
    }

    protected val client: WebTestClient by lazy {
        WebTestClient.bindToServer().baseUrl("http://localhost:$port").build()
    }

    protected fun clientAuthenticatedAs(
        userId: String,
        profile: IdTokenProfile = IdTokenProfile.default(userId),
    ): WebTestClient =
        client.mutate()
            .defaultHeader("Authorization", "Bearer ${signedToken(userId)}")
            .defaultHeader("X-Id-Token", signedIdToken(userId, profile))
            .build()

    protected fun clientAuthenticatedAsAdmin(): WebTestClient =
        client.mutate()
            .defaultHeader("Authorization", "Bearer ${signedAdminToken()}")
            .build()

    protected data class IdTokenProfile(
        val givenName: String,
        val surname: String,
        val email: String,
        val emailVerified: Boolean = true,
    ) {
        companion object {
            fun default(userId: String) = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        }
    }

    private fun signedToken(userId: String): String =
        sign(
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subjectOf(userId))
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(Instant.now().plusSeconds(1800)))
                .claim(userIdClaim, userId)
                .claim("permissions", PLAYER_PERMISSIONS)
                .build(),
        )

    private fun signedAdminToken(): String =
        sign(
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("$adminClientId@clients")
                .audience(audience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(Instant.now().plusSeconds(1800)))
                .claim("azp", adminClientId)
                .claim("gty", "client-credentials")
                .claim("scope", ADMIN_SCOPES.joinToString(" "))
                .build(),
        )

    private fun signedIdToken(
        userId: String,
        profile: IdTokenProfile,
    ): String =
        sign(
            JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subjectOf(userId))
                .audience(idTokenAudience)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(Instant.now().plusSeconds(1800)))
                .claim("given_name", profile.givenName)
                .claim("family_name", profile.surname)
                .claim("email", profile.email)
                .claim("email_verified", profile.emailVerified)
                .build(),
        )

    private fun subjectOf(userId: String) = "e2e|$userId"

    private fun sign(claims: JWTClaimsSet): String {
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.keyID).build(), claims)
        jwt.sign(RSASSASigner(signingKey))
        return jwt.serialize()
    }

    companion object {
        private val PLAYER_PERMISSIONS =
            listOf(
                "board:add-note",
                "board:edit-note",
                "board:remove-note",
                "catalogue:purchase",
                "cases:search",
                "catalogue:create",
                "catalogue:delete",
                "catalogue:find",
                "catalogue:publish",
                "catalogue:search",
                "investigations:abandon",
                "investigations:create",
                "investigations:issue-invite-code",
                "investigations:reveal-hint",
                "investigations:reveal-solution",
                "investigations:start-intro",
                "investigations:solve",
                "investigations:start-accusation",
                "investigations:unlock-next-stage",
                "members:register-lead",
                "members:remove",
            )
        private val ADMIN_SCOPES = listOf("catalogue:create", "catalogue:publish", "catalogue:delete", "catalogue:search", "documents:store", "documents:delete")
        private val storage: WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply { start() }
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
            registry.add("mystery.storage.endpoint") { storage.baseUrl() }
        }
    }
}
