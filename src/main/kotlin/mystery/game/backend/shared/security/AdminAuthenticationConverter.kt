package mystery.game.backend.shared.security

import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtGrantedAuthoritiesConverterAdapter

fun adminAuthenticationConverter(): ReactiveJwtAuthenticationConverter =
    ReactiveJwtAuthenticationConverter().apply {
        setPrincipalClaimName(SUBJECT_CLAIM)
        setJwtGrantedAuthoritiesConverter(
            ReactiveJwtGrantedAuthoritiesConverterAdapter(
                JwtGrantedAuthoritiesConverter().apply {
                    setAuthoritiesClaimName(SCOPE_CLAIM)
                    setAuthorityPrefix("")
                },
            ),
        )
    }

private const val SUBJECT_CLAIM = "sub"
private const val SCOPE_CLAIM = "scope"
