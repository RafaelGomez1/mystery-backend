package mystery.game.backend.shared.security

import com.nimbusds.jwt.JWTParser
import org.springframework.http.HttpHeaders
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import java.text.ParseException

class AdminTokenRequestMatcher(
    private val adminClientId: String,
) : ServerWebExchangeMatcher {
    private val routes =
        OrServerWebExchangeMatcher(ADMIN_SCOPE_RULES.flatMap { rule -> rule.methods.map { PathPatternParserServerWebExchangeMatcher(rule.pattern, it) } })

    override fun matches(exchange: ServerWebExchange): Mono<MatchResult> =
        routes.matches(exchange).flatMap { route ->
            if (route.isMatch && authorizedParty(exchange) == adminClientId) MatchResult.match() else MatchResult.notMatch()
        }

    // Routing only: the token is read without verification, the admin chain verifies it fully.
    private fun authorizedParty(exchange: ServerWebExchange): String? {
        val header = exchange.request.headers.getFirst(HttpHeaders.AUTHORIZATION) ?: return null
        if (!header.startsWith(BEARER_PREFIX, ignoreCase = true)) return null
        return try {
            JWTParser.parse(header.substring(BEARER_PREFIX.length).trim()).jwtClaimsSet?.getStringClaim(AUTHORIZED_PARTY_CLAIM)
        } catch (_: ParseException) {
            null
        }
    }

    private companion object {
        const val BEARER_PREFIX = "Bearer "
        const val AUTHORIZED_PARTY_CLAIM = "azp"
    }
}
