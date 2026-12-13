package mystery.game.backend.shared.security

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder

class AdminAccessTokenDecoder(
    val decoder: ReactiveJwtDecoder,
)

fun buildAdminAccessTokenDecoder(
    jwkSetUri: String,
    issuer: String,
    audience: String,
    adminClientId: String,
    userIdClaim: String,
): AdminAccessTokenDecoder {
    check(adminClientId.isNotBlank()) { "mystery.security.jwt.admin-client-id must not be blank" }
    val decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build()
    decoder.setJwtValidator(
        DelegatingOAuth2TokenValidator(
            JwtValidators.createDefaultWithIssuer(issuer),
            claimValidator("aud") { it is Collection<*> && audience in it },
            claimValidator("azp") { it == adminClientId },
            claimValidator("gty") { it == CLIENT_CREDENTIALS_GRANT },
            claimValidator(userIdClaim) { it == null },
        ),
    )
    return AdminAccessTokenDecoder(decoder)
}

private const val CLIENT_CREDENTIALS_GRANT = "client-credentials"
