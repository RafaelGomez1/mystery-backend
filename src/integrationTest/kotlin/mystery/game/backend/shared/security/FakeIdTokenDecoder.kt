package mystery.game.backend.shared.security

import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import reactor.core.publisher.Mono
import java.time.Instant

class FakeIdTokenDecoder {
    private val accepted = mutableMapOf<String, Jwt>()

    fun accept(
        token: String,
        subject: String,
        claims: Map<String, Any> = emptyMap(),
    ) {
        accepted[token] =
            Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(1800))
                .claims { it.putAll(claims) }
                .build()
    }

    fun reset() = accepted.clear()

    fun asDecoder(): ReactiveJwtDecoder =
        ReactiveJwtDecoder { token -> accepted[token]?.let { Mono.just(it) } ?: Mono.error(BadJwtException("not accepted")) }
}
