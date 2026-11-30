package mystery.game.backend.shared.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import org.springframework.http.HttpMethod
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.web.server.SecurityWebFilterChain

@Configuration
@EnableWebFluxSecurity
class SecurityConfiguration(
    @Value("\${mystery.security.open-investigation-creation:false}")
    private val openInvestigationCreation: Boolean,
    private val environment: Environment,
) {

    @Bean
    fun securityWebFilterChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        check(!openInvestigationCreation || environment.acceptsProfiles(Profiles.of("local", "test"))) {
            "mystery.security.open-investigation-creation can only be enabled with the local or test profile"
        }
        return http
            .csrf { it.disable() }
            .authorizeExchange { exchanges ->
                exchanges.pathMatchers(*PUBLIC_PATHS).permitAll()
                if (openInvestigationCreation) exchanges.pathMatchers(HttpMethod.POST, INVESTIGATIONS_PATH).permitAll()
                exchanges.anyExchange().authenticated()
            }
            .oauth2ResourceServer { it.jwt(Customizer.withDefaults()) }
            .build()
    }

    private companion object {
        const val INVESTIGATIONS_PATH = "/api/investigations"
        val PUBLIC_PATHS = arrayOf("/scalar", "/scalar/**", "/openapi.yaml")
    }
}
