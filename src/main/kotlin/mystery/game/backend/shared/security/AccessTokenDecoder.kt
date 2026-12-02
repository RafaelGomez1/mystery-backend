package mystery.game.backend.shared.security

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import java.util.UUID

fun buildAccessTokenDecoder(
    jwkSetUri: String,
    issuer: String,
    audience: String,
    userIdClaim: String,
    authorizedParty: String = "",
): ReactiveJwtDecoder {
    val decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build()
    val validators =
        buildList {
            add(JwtValidators.createDefaultWithIssuer(issuer))
            add(claimValidator("aud") { it is Collection<*> && audience in it })
            add(claimValidator(userIdClaim) { it is String && it.isUuid() })
            if (authorizedParty.isNotBlank()) add(claimValidator("azp") { it == authorizedParty })
        }
    decoder.setJwtValidator(DelegatingOAuth2TokenValidator(validators))
    return decoder
}

internal fun claimValidator(
    claim: String,
    accepts: (Any?) -> Boolean,
): OAuth2TokenValidator<Jwt> =
    OAuth2TokenValidator { jwt ->
        if (accepts(jwt.claims[claim])) {
            OAuth2TokenValidatorResult.success()
        } else {
            OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "The $claim claim is missing or not accepted", null))
        }
    }

private fun String.isUuid(): Boolean =
    try {
        UUID.fromString(this)
        true
    } catch (_: IllegalArgumentException) {
        false
    }
