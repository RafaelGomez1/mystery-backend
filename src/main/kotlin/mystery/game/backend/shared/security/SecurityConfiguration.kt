package mystery.game.backend.shared.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import mystery.game.backend.shared.clock.Clock
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.reactive.CorsConfigurationSource
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource
import tools.jackson.databind.json.JsonMapper

@Configuration
@EnableWebFluxSecurity
class SecurityConfiguration(
    @Value("\${mystery.security.open-investigation-events:false}")
    private val openInvestigationEvents: Boolean,
    private val environment: Environment,
) {

    @Bean
    fun accessTokenDecoder(
        @Value("\${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") jwkSetUri: String,
        @Value("\${mystery.security.jwt.issuer}") issuer: String,
        @Value("\${mystery.security.jwt.audience}") audience: String,
        @Value("\${mystery.security.jwt.user-id-claim}") userIdClaim: String,
        @Value("\${mystery.security.jwt.authorized-party:}") authorizedParty: String,
    ): ReactiveJwtDecoder = buildAccessTokenDecoder(jwkSetUri, issuer, audience, userIdClaim, authorizedParty)

    @Bean
    fun accessTokenAuthenticationConverter(
        @Value("\${mystery.security.jwt.user-id-claim}") userIdClaim: String,
    ): ReactiveJwtAuthenticationConverter =
        ReactiveJwtAuthenticationConverter().apply { setPrincipalClaimName(userIdClaim) }

    @Bean
    fun corsConfigurationSource(
        @Value("\${mystery.cors.allowed-origins:}") origins: List<String>,
    ): CorsConfigurationSource {
        val source = UrlBasedCorsConfigurationSource()
        if (origins.isNotEmpty()) {
            val configuration =
                CorsConfiguration().apply {
                    allowedOrigins = origins
                    allowedMethods = listOf("GET", "POST", "PUT", "DELETE", "OPTIONS")
                    allowedHeaders = listOf("Authorization", "Content-Type", "Last-Event-ID")
                    maxAge = PREFLIGHT_MAX_AGE_SECONDS
                }
            source.registerCorsConfiguration("$API_PREFIX/**", configuration)
        }
        return source
    }

    @Bean
    fun securityWebFilterChain(
        http: ServerHttpSecurity,
        decoder: ReactiveJwtDecoder,
        converter: ReactiveJwtAuthenticationConverter,
        corsConfigurationSource: CorsConfigurationSource,
        clock: Clock,
        jsonMapper: JsonMapper,
    ): SecurityWebFilterChain {
        val unauthorized = UnauthorizedEntryPoint(clock, jsonMapper)
        check(!openInvestigationEvents || environment.acceptsProfiles(Profiles.of("local", "test"))) {
            "mystery.security.open-investigation-events can only be enabled with the local or test profile"
        }
        return http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized) }
            .authorizeExchange { exchanges ->
                exchanges.pathMatchers(*PUBLIC_PATHS).permitAll()
                if (openInvestigationEvents) {
                    exchanges.pathMatchers(HttpMethod.GET, EVENTS_PATH, EVENTS_HISTORY_PATH).permitAll()
                }
                exchanges.pathMatchers(HttpMethod.POST, *PUBLIC_MEMBER_PATHS).permitAll()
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

    private companion object {
        const val API_PREFIX = "/v1/api"
        const val PREFLIGHT_MAX_AGE_SECONDS = 3600L
        const val INVESTIGATIONS_PATH = "$API_PREFIX/investigations"
        const val EVENTS_PATH = "$INVESTIGATIONS_PATH/*/events"
        const val EVENTS_HISTORY_PATH = "$EVENTS_PATH/history"
        const val MEMBERS_PATH = "$INVESTIGATIONS_PATH/*/members"
        val PUBLIC_MEMBER_PATHS = arrayOf("$MEMBERS_PATH/display", "$MEMBERS_PATH/detective")
        val PUBLIC_PATHS = arrayOf("/scalar", "/scalar/**", "/openapi.yaml")
    }
}
