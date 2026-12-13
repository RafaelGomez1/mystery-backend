package mystery.game.backend.cases.catalogue.infrastructure.security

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
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.delete.DeleteCatalogueCaseCommand
import mystery.game.backend.cases.catalogue.application.delete.DeleteCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommand
import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQuery
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQueryHandler
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.catalogue.infrastructure.rest.create.CreateCatalogueCaseController
import mystery.game.backend.cases.catalogue.infrastructure.rest.delete.DeleteCatalogueCaseController
import mystery.game.backend.cases.catalogue.infrastructure.rest.publish.PublishCatalogueCaseController
import mystery.game.backend.cases.catalogue.infrastructure.rest.search.SearchCatalogueCasesController
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.WebExchangeDependencies
import mystery.game.backend.shared.rest.GlobalExceptionHandler
import mystery.game.backend.shared.security.SecurityConfiguration
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Date
import java.util.UUID
import kotlin.test.assertTrue

@WebFluxTest(
    controllers = [
        CreateCatalogueCaseController::class,
        PublishCatalogueCaseController::class,
        DeleteCatalogueCaseController::class,
        SearchCatalogueCasesController::class,
    ],
)
@Import(
    SecurityConfiguration::class,
    CatalogueAdminSecurityConfiguration::class,
    GlobalExceptionHandler::class,
    WebExchangeDependencies::class,
    CatalogueCaseExceptionHandler::class,
)
class CatalogueAdminSecurityTest {
    @Autowired
    private lateinit var client: WebTestClient

    @MockitoBean
    private lateinit var clock: Clock

    @MockitoBean
    private lateinit var createHandler: CreateCatalogueCaseCommandHandler

    @MockitoBean
    private lateinit var publishHandler: PublishCatalogueCaseCommandHandler

    @MockitoBean
    private lateinit var deleteHandler: DeleteCatalogueCaseCommandHandler

    @MockitoBean
    private lateinit var searchHandler: SearchCatalogueCasesQueryHandler

    @Value("\${mystery.security.jwt.issuer}")
    private lateinit var issuer: String

    @Value("\${mystery.security.jwt.audience}")
    private lateinit var audience: String

    @Value("\${mystery.security.jwt.user-id-claim}")
    private lateinit var userIdClaim: String

    @Value("\${mystery.security.jwt.admin-client-id}")
    private lateinit var adminClientId: String

    @BeforeEach
    fun stubClock() =
        runTest {
            Mockito.`when`(clock.now()).thenReturn(NOW)
            Mockito.`when`(searchHandler.handle(SearchCatalogueCasesQuery)).thenReturn(emptyList())
        }

    @Test
    fun `an admin token with the scope reaches the create operation`() {
        client.post().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:create"))
            .contentType(MediaType.APPLICATION_JSON).bodyValue("{}")
            .exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)
    }

    @Test
    fun `an admin token with the scope publishes a catalogue case`() =
        runTest {
            client.post().uri("$CATALOGUE_CASE/publish").header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:publish"))
                .exchange()
                .expectStatus().isNoContent

            Mockito.verify(publishHandler).handle(PublishCatalogueCaseCommand(CATALOGUE_CASE_ID))
        }

    @Test
    fun `an admin token with the scope deletes a catalogue case`() =
        runTest {
            client.delete().uri(CATALOGUE_CASE).header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:delete"))
                .exchange()
                .expectStatus().isNoContent

            Mockito.verify(deleteHandler).handle(DeleteCatalogueCaseCommand(CATALOGUE_CASE_ID))
        }

    @Test
    fun `an admin token with the scope lists the catalogue`() {
        client.get().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:search"))
            .exchange()
            .expectStatus().isOk
            .expectBody().json("[]", JsonCompareMode.STRICT)
    }

    @Test
    fun `a user token with the scope lists the catalogue`() {
        client.get().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, userBearer("catalogue:search"))
            .exchange()
            .expectStatus().isOk
            .expectBody().json("[]", JsonCompareMode.STRICT)
    }

    @Test
    fun `an admin token without the scope is forbidden on every catalogue case operation`() {
        val token = adminBearer("catalogue:search")

        expectForbidden(client.post().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, token).contentType(MediaType.APPLICATION_JSON).bodyValue("{}"))
        expectForbidden(client.post().uri("$CATALOGUE_CASE/publish").header(HttpHeaders.AUTHORIZATION, token))
        expectForbidden(client.delete().uri(CATALOGUE_CASE).header(HttpHeaders.AUTHORIZATION, token))
        expectForbidden(client.get().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, adminBearer()))
        verifyNoHandlerCalled()
    }

    @Test
    fun `a user token is forbidden on the admin operations even with their scopes`() {
        val token = userBearer("catalogue:create", "catalogue:publish", "catalogue:delete", "catalogue:search")

        expectForbidden(client.post().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, token).contentType(MediaType.APPLICATION_JSON).bodyValue("{}"))
        expectForbidden(client.post().uri("$CATALOGUE_CASE/publish").header(HttpHeaders.AUTHORIZATION, token))
        expectForbidden(client.delete().uri(CATALOGUE_CASE).header(HttpHeaders.AUTHORIZATION, token))
        verifyNoHandlerCalled()
    }

    @Test
    fun `an admin token signed with another key is unauthorized`() {
        client.post().uri("$CATALOGUE_CASE/publish").header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:publish", key = otherKey))
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        verifyNoHandlerCalled()
    }

    @Test
    fun `a token of the admin client obtained with another grant is unauthorized`() {
        client.post().uri("$CATALOGUE_CASE/publish").header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:publish", grantType = "password"))
            .exchange()
            .expectStatus().isUnauthorized

        verifyNoHandlerCalled()
    }

    @Test
    fun `a HEAD request to the catalogue with an admin token with the scope passes security`() {
        client.head().uri(CATALOGUE_CASES).header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:search"))
            .exchange()
            .expectStatus().isOk
    }

    @Test
    fun `an admin token is unauthorized when listing the cases of a user`() {
        client.get().uri("/v1/api/cases").header(HttpHeaders.AUTHORIZATION, adminBearer(*ALL_SCOPES, "cases:search"))
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)
    }

    @Test
    fun `a preflight of creating a catalogue case from an allowed origin is answered with the cors headers`() {
        client.mutate().baseUrl("http://api.example.test").build()
            .options().uri(CATALOGUE_CASES)
            .header(HttpHeaders.AUTHORIZATION, adminBearer("catalogue:create"))
            .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION)
            .exchange()
            .expectStatus().isOk
            .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN)
            .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true")
            .expectHeader().value(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS) { assertTrue(HttpMethod.POST.name() in it.split(",").map(String::trim)) }
            .expectHeader().value(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS) { assertTrue(HttpHeaders.AUTHORIZATION in it.split(",").map(String::trim)) }

        verifyNoHandlerCalled()
    }

    @ParameterizedTest
    @ValueSource(strings = ["/v1/api/catalogue/cases/$CATALOGUE_CASE_ID/purchase", "/v1/api/users", "/v1/api/investigations", "/v1/api/investigations/$CATALOGUE_CASE_ID/events"])
    fun `an admin token is unauthorized outside the catalogue case operations`(path: String) {
        client.post().uri(path).header(HttpHeaders.AUTHORIZATION, adminBearer(*ALL_SCOPES, "catalogue:purchase", "investigations:create"))
            .contentType(MediaType.APPLICATION_JSON).bodyValue("{}")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)
    }

    private fun expectForbidden(request: WebTestClient.RequestHeadersSpec<*>) {
        request.exchange()
            .expectStatus().isForbidden
            .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)
    }

    private fun verifyNoHandlerCalled() = Mockito.verifyNoInteractions(createHandler, publishHandler, deleteHandler, searchHandler)

    private fun adminBearer(
        vararg scopes: String,
        grantType: String = "client-credentials",
        key: RSAKey = signingKey,
    ): String =
        bearer(
            JWTClaimsSet.Builder()
                .subject("$adminClientId@clients")
                .claim("azp", adminClientId)
                .claim("gty", grantType)
                .claim("scope", scopes.joinToString(" ")),
            key,
        )

    private fun userBearer(vararg permissions: String): String =
        bearer(
            JWTClaimsSet.Builder()
                .subject("auth0|someone")
                .claim("azp", "dummy-spa-client-id")
                .claim(userIdClaim, UUID.randomUUID().toString())
                .claim("permissions", permissions.toList()),
            signingKey,
        )

    private fun bearer(
        claims: JWTClaimsSet.Builder,
        key: RSAKey,
    ): String {
        val jwt =
            SignedJWT(
                JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(),
                claims.issuer(issuer)
                    .audience(audience)
                    .issueTime(Date.from(Instant.now().minusSeconds(10)))
                    .expirationTime(Date.from(Instant.now().plusSeconds(1800)))
                    .build(),
            )
        jwt.sign(RSASSASigner(key))
        return "Bearer ${jwt.serialize()}"
    }

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    companion object {
        private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
        private const val CATALOGUE_CASES = "/v1/api/catalogue/cases"
        private const val CATALOGUE_CASE = "$CATALOGUE_CASES/$CATALOGUE_CASE_ID"
        private const val ALLOWED_ORIGIN = "http://allowed.example.test"
        private const val NOW_JSON = "2026-11-29T10:00:00Z"
        private val NOW: OffsetDateTime = OffsetDateTime.parse(NOW_JSON)
        private val ALL_SCOPES = arrayOf("catalogue:create", "catalogue:publish", "catalogue:delete", "catalogue:search")
        private val signingKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
        private val otherKey: RSAKey = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("test-key").generate()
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
        @AfterAll
        fun stopJwks() = jwks.stop()

        @JvmStatic
        @DynamicPropertySource
        fun jwkSetUri(registry: DynamicPropertyRegistry) {
            registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri") { "${jwks.baseUrl()}/jwks.json" }
        }
    }
}
