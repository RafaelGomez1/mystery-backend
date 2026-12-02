package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder

data class IdTokenClaims(
    val givenName: String?,
    val surname: String?,
    val email: String?,
)

class IdTokenProfileExtractor(
    private val decoder: ReactiveJwtDecoder,
) {
    suspend fun extract(
        idToken: String,
        accessTokenSubject: String,
    ): IdTokenClaims {
        if (idToken.isBlank()) throw InvalidIdTokenException()
        val jwt =
            try {
                decoder.decode(idToken).awaitSingle()
            } catch (_: JwtException) {
                throw InvalidIdTokenException()
            }
        if (jwt.subject != accessTokenSubject) throw InvalidIdTokenException()
        return IdTokenClaims(
            givenName = jwt.textClaim("given_name"),
            surname = jwt.textClaim("family_name"),
            email = jwt.textClaim("email")?.takeIf { jwt.emailVerified() },
        )
    }

    private fun Jwt.emailVerified(): Boolean = claims["email_verified"].let { it == true || it == "true" }

    private fun Jwt.textClaim(name: String): String? =
        (claims[name] as? String)?.takeIf { it.isNotBlank() }
}
