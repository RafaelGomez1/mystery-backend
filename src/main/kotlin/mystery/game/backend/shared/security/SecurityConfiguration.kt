package mystery.game.backend.shared.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.rest.API_PREFIX
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtGrantedAuthoritiesConverterAdapter
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.reactive.CorsConfigurationSource
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource
import tools.jackson.databind.json.JsonMapper

@Configuration
@EnableWebFluxSecurity
class SecurityConfiguration {

    @Bean
    fun accessTokenDecoder(
        @Value("\${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") jwkSetUri: String,
        @Value("\${mystery.security.jwt.issuer}") issuer: String,
        @Value("\${mystery.security.jwt.audience}") audience: String,
        @Value("\${mystery.security.jwt.user-id-claim}") userIdClaim: String,
        @Value("\${mystery.security.jwt.authorized-party:}") authorizedParty: String,
    ): ReactiveJwtDecoder = buildAccessTokenDecoder(jwkSetUri, issuer, audience, userIdClaim, authorizedParty)

    @Bean
    fun adminAccessTokenDecoder(
        @Value("\${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") jwkSetUri: String,
        @Value("\${mystery.security.jwt.issuer}") issuer: String,
        @Value("\${mystery.security.jwt.audience}") audience: String,
        @Value("\${mystery.security.jwt.admin-client-id}") adminClientId: String,
        @Value("\${mystery.security.jwt.user-id-claim}") userIdClaim: String,
        @Value("\${mystery.security.jwt.authorized-party:}") authorizedParty: String,
    ): AdminAccessTokenDecoder {
        check(authorizedParty.isBlank() || adminClientId != authorizedParty) {
            "mystery.security.jwt.admin-client-id must differ from mystery.security.jwt.authorized-party"
        }
        return buildAdminAccessTokenDecoder(jwkSetUri, issuer, audience, adminClientId, userIdClaim)
    }

    @Bean
    fun idTokenProfileExtractor(
        @Value("\${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") jwkSetUri: String,
        @Value("\${mystery.security.jwt.issuer}") issuer: String,
        @Value("\${mystery.security.jwt.id-token-audience}") idTokenAudience: String,
    ): IdTokenProfileExtractor = IdTokenProfileExtractor(buildIdTokenDecoder(jwkSetUri, issuer, idTokenAudience))

    @Bean
    fun accessTokenAuthenticationConverter(
        @Value("\${mystery.security.jwt.user-id-claim}") userIdClaim: String,
    ): ReactiveJwtAuthenticationConverter =
        ReactiveJwtAuthenticationConverter().apply {
            setPrincipalClaimName(userIdClaim)
            setJwtGrantedAuthoritiesConverter(ReactiveJwtGrantedAuthoritiesConverterAdapter(permissionsConverter()))
        }

    @Bean
    fun corsConfigurationSource(
        @Value("\${mystery.cors.allowed-origins:}") origins: List<String>,
    ): CorsConfigurationSource {
        check("*" !in origins) { "mystery.cors.allowed-origins cannot contain * because credentials are allowed" }
        val source = UrlBasedCorsConfigurationSource()
        if (origins.isNotEmpty()) {
            val configuration =
                CorsConfiguration().apply {
                    allowedOrigins = origins
                    allowCredentials = true
                    allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                    allowedHeaders = listOf("Authorization", "Content-Type", "Last-Event-ID", "X-Id-Token")
                    maxAge = PREFLIGHT_MAX_AGE_SECONDS
                }
            source.registerCorsConfiguration("$API_PREFIX/**", configuration)
        }
        return source
    }

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    fun securityWebFilterChain(
        http: ServerHttpSecurity,
        decoder: ReactiveJwtDecoder,
        converter: ReactiveJwtAuthenticationConverter,
        corsConfigurationSource: CorsConfigurationSource,
        clock: Clock,
        jsonMapper: JsonMapper,
    ): SecurityWebFilterChain {
        val unauthorized = UnauthorizedEntryPoint(clock, jsonMapper)
        val forbidden = ForbiddenAccessDeniedHandler(clock, jsonMapper)
        return http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden) }
            .authorizeExchange { exchanges ->
                exchanges.pathMatchers(*PUBLIC_PATHS).permitAll()
                exchanges.pathMatchers(HttpMethod.POST, *PUBLIC_MEMBER_PATHS).permitAll()
                exchanges.pathMatchers(HttpMethod.POST, CASE_DOCUMENTS_PATH).permitAll()
                exchanges.pathMatchers(HttpMethod.DELETE, CASE_DOCUMENTS_PATH).permitAll()
                SCOPE_RULES.forEach { rule ->
                    rule.methods.forEach {
                        val access = exchanges.pathMatchers(it, rule.pattern)
                        if (Caller.USER in rule.callers) access.hasAuthority(rule.scope) else access.denyAll()
                    }
                }
                exchanges.anyExchange().authenticated()
            }
            .oauth2ResourceServer { resourceServer ->
                resourceServer.authenticationEntryPoint(unauthorized)
                resourceServer.jwt { jwt ->
                    jwt.jwtDecoder(decoder)
                    jwt.jwtAuthenticationConverter(converter)
                }
            }
            .build()
    }

    private fun permissionsConverter() =
        JwtGrantedAuthoritiesConverter().apply {
            setAuthoritiesClaimName(PERMISSIONS_CLAIM)
            setAuthorityPrefix("")
        }

    private companion object {
        const val PERMISSIONS_CLAIM = "permissions"
        const val PREFLIGHT_MAX_AGE_SECONDS = 3600L
        const val CASE_DOCUMENTS_PATH = "$API_PREFIX/catalogue/cases/*/documents"
        val PUBLIC_MEMBER_PATHS = arrayOf("$INVESTIGATIONS_PATH/members/display", "$INVESTIGATIONS_PATH/members/detective")
        val PUBLIC_PATHS = arrayOf("/scalar", "/scalar/**", "/openapi.yaml")
    }
}
