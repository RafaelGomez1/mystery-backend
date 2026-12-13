package mystery.game.backend.shared.security

import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.PlainJWT
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import reactor.core.publisher.Mono
import java.time.Instant
import java.util.UUID

class FakeAdminTokenDecoder {
    private val accepted = mutableMapOf<String, Jwt>()

    fun accept(
        clientId: String,
        vararg scopes: String,
    ): String {
        val token = unacceptedToken(clientId)
        accepted[token] =
            Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject("$clientId@clients")
                .claim("azp", clientId)
                .claim("gty", "client-credentials")
                .claim("scope", scopes.joinToString(" "))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(1800))
                .build()
        return token
    }

    fun unacceptedToken(clientId: String): String =
        PlainJWT(JWTClaimsSet.Builder().jwtID(UUID.randomUUID().toString()).subject("$clientId@clients").claim("azp", clientId).build()).serialize()

    fun reset() = accepted.clear()

    fun asDecoder(): ReactiveJwtDecoder =
        ReactiveJwtDecoder { token -> accepted[token]?.let { Mono.just(it) } ?: Mono.error(BadJwtException("not accepted")) }
}
