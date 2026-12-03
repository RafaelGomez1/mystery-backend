package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.shared.rest.partCookieName
import org.springframework.security.core.Authentication
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

class ParticipantCookieAuthenticationConverter(
    private val seatPaths: List<PathPatternParserServerWebExchangeMatcher>,
) : ServerAuthenticationConverter {
    override fun convert(exchange: ServerWebExchange): Mono<Authentication> =
        Flux.fromIterable(seatPaths)
            .concatMap { it.matches(exchange) }
            .filter { it.isMatch }
            .next()
            .flatMap { match ->
                val investigationId = match.variables.getValue(INVESTIGATION_ID_VARIABLE).toString()
                val cookie = exchange.request.cookies.getFirst(partCookieName(investigationId))
                Mono.justOrEmpty(cookie?.value?.takeIf { it.isNotBlank() }?.let { PartCredentials(investigationId, it) })
            }

    companion object {
        const val INVESTIGATION_ID_VARIABLE = "investigationId"
    }
}
