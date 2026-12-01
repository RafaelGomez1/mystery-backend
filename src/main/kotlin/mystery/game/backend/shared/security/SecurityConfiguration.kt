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
    @Value("\${mystery.security.open-investigation-events:false}")
    private val openInvestigationEvents: Boolean,
    @Value("\${mystery.security.open-investigation-members:false}")
    private val openInvestigationMembers: Boolean,
    private val environment: Environment,
) {

    @Bean
    fun securityWebFilterChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        check(!openInvestigationCreation || environment.acceptsProfiles(Profiles.of("local", "test"))) {
            "mystery.security.open-investigation-creation can only be enabled with the local or test profile"
        }
        check(!openInvestigationEvents || environment.acceptsProfiles(Profiles.of("local", "test"))) {
            "mystery.security.open-investigation-events can only be enabled with the local or test profile"
        }
        check(!openInvestigationMembers || environment.acceptsProfiles(Profiles.of("local", "test"))) {
            "mystery.security.open-investigation-members can only be enabled with the local or test profile"
        }
        return http
            .csrf { it.disable() }
            .authorizeExchange { exchanges ->
                exchanges.pathMatchers(*PUBLIC_PATHS).permitAll()
                if (openInvestigationCreation) exchanges.pathMatchers(HttpMethod.POST, INVESTIGATIONS_PATH).permitAll()
                if (openInvestigationEvents) {
                    exchanges.pathMatchers(HttpMethod.POST, EVENTS_PATH).permitAll()
                    exchanges.pathMatchers(HttpMethod.GET, EVENTS_PATH, EVENTS_HISTORY_PATH).permitAll()
                }
                exchanges.pathMatchers(HttpMethod.POST, *PUBLIC_MEMBER_PATHS).permitAll()
                if (openInvestigationMembers) {
                    exchanges.pathMatchers(HttpMethod.POST, INVITE_CODE_PATH).permitAll()
                    exchanges.pathMatchers(HttpMethod.GET, MEMBERS_PATH).permitAll()
                    exchanges.pathMatchers(HttpMethod.DELETE, MEMBER_PATH).permitAll()
                }
                exchanges.anyExchange().authenticated()
            }
            .oauth2ResourceServer { it.jwt(Customizer.withDefaults()) }
            .build()
    }

    private companion object {
        const val API_PREFIX = "/v1/api"
        const val INVESTIGATIONS_PATH = "$API_PREFIX/investigations"
        const val EVENTS_PATH = "$INVESTIGATIONS_PATH/*/events"
        const val EVENTS_HISTORY_PATH = "$EVENTS_PATH/history"
        const val INVITE_CODE_PATH = "$INVESTIGATIONS_PATH/*/invite-code"
        const val MEMBERS_PATH = "$INVESTIGATIONS_PATH/*/members"
        const val MEMBER_PATH = "$MEMBERS_PATH/*"
        val PUBLIC_MEMBER_PATHS = arrayOf("$MEMBERS_PATH/display", "$MEMBERS_PATH/detective")
        val PUBLIC_PATHS = arrayOf("/scalar", "/scalar/**", "/openapi.yaml")
    }
}
