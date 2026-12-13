package mystery.game.backend.cases.catalogue.infrastructure.security

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.security.ADMIN_SCOPE_RULES
import mystery.game.backend.shared.security.AdminAccessTokenDecoder
import mystery.game.backend.shared.security.AdminTokenRequestMatcher
import mystery.game.backend.shared.security.ForbiddenAccessDeniedHandler
import mystery.game.backend.shared.security.UnauthorizedEntryPoint
import mystery.game.backend.shared.security.adminAuthenticationConverter
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository
import org.springframework.web.cors.reactive.CorsConfigurationSource
import tools.jackson.databind.json.JsonMapper

@Configuration
@EnableWebFluxSecurity
class CatalogueAdminSecurityConfiguration {
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 1)
    fun catalogueAdminSecurityWebFilterChain(
        http: ServerHttpSecurity,
        adminDecoder: AdminAccessTokenDecoder,
        @Value("\${mystery.security.jwt.admin-client-id}") adminClientId: String,
        corsConfigurationSource: CorsConfigurationSource,
        clock: Clock,
        jsonMapper: JsonMapper,
    ): SecurityWebFilterChain {
        val unauthorized = UnauthorizedEntryPoint(clock, jsonMapper)
        val forbidden = ForbiddenAccessDeniedHandler(clock, jsonMapper)
        return http
            .securityMatcher(AdminTokenRequestMatcher(adminClientId))
            .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            .csrf { it.disable() }
            .httpBasic { it.disable() }
            .formLogin { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden) }
            .authorizeExchange { exchanges ->
                ADMIN_SCOPE_RULES.forEach { rule -> rule.methods.forEach { exchanges.pathMatchers(it, rule.pattern).hasAuthority(rule.scope) } }
                exchanges.anyExchange().denyAll()
            }
            .oauth2ResourceServer { resourceServer ->
                resourceServer.authenticationEntryPoint(unauthorized)
                resourceServer.jwt { jwt ->
                    jwt.jwtDecoder(adminDecoder.decoder)
                    jwt.jwtAuthenticationConverter(adminAuthenticationConverter())
                }
            }
            .build()
    }
}
