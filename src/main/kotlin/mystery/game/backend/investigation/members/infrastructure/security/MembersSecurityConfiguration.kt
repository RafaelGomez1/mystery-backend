package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.security.ForbiddenAccessDeniedHandler
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import mystery.game.backend.shared.security.UnauthorizedEntryPoint
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.authorization.AuthorizationDecision
import org.springframework.security.authorization.ReactiveAuthorizationManager
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.SecurityWebFiltersOrder
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.authentication.AuthenticationWebFilter
import org.springframework.security.web.server.authorization.AuthorizationContext
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher
import org.springframework.web.cors.reactive.CorsConfigurationSource
import tools.jackson.databind.json.JsonMapper

@Configuration
@EnableWebFluxSecurity
class MembersSecurityConfiguration {
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    fun participantSecurityWebFilterChain(
        http: ServerHttpSecurity,
        handler: AuthenticateMemberQueryHandler,
        corsConfigurationSource: CorsConfigurationSource,
        clock: Clock,
        jsonMapper: JsonMapper,
    ): SecurityWebFilterChain {
        val unauthorized = UnauthorizedEntryPoint(clock, jsonMapper)
        val forbidden = ForbiddenAccessDeniedHandler(clock, jsonMapper)
        val seatRequests =
            OrServerWebExchangeMatcher(
                SEAT_ROUTES.flatMap {
                    listOf(
                        PathPatternParserServerWebExchangeMatcher(it.pattern, HttpMethod.GET),
                        PathPatternParserServerWebExchangeMatcher(it.pattern, HttpMethod.HEAD),
                    )
                },
            )
        val authentication =
            AuthenticationWebFilter(ParticipantAuthenticationManager(handler)).apply {
                setServerAuthenticationConverter(ParticipantCookieAuthenticationConverter(SEAT_ROUTES))
                setAuthenticationFailureHandler(ParticipantAuthenticationFailureHandler(unauthorized, clock, jsonMapper))
                setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            }
        return http
            .securityMatcher(seatRequests)
            .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            .csrf { it.disable() }
            .httpBasic { it.disable() }
            .formLogin { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden) }
            .authorizeExchange { exchanges ->
                SEAT_ROUTES.forEach { route ->
                    listOf(HttpMethod.GET, HttpMethod.HEAD).forEach { method ->
                        exchanges.pathMatchers(method, route.pattern).access(roleIn(route.roles))
                    }
                }
                exchanges.anyExchange().authenticated()
            }
            .addFilterAt(authentication, SecurityWebFiltersOrder.AUTHENTICATION)
            .build()
    }

    private fun roleIn(roles: Set<ParticipantRole>): ReactiveAuthorizationManager<AuthorizationContext> =
        ReactiveAuthorizationManager { authentication, _ ->
            authentication.map { AuthorizationDecision(it is ParticipantAuthentication && it.role in roles) }
        }
}
