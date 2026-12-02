package mystery.game.backend.shared.security

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder

fun buildIdTokenDecoder(
    jwkSetUri: String,
    issuer: String,
    idTokenAudience: String,
): ReactiveJwtDecoder {
    val decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build()
    decoder.setJwtValidator(
        DelegatingOAuth2TokenValidator(
            JwtValidators.createDefaultWithIssuer(issuer),
            claimValidator("aud") { it is Collection<*> && idTokenAudience in it },
        ),
    )
    return decoder
}
