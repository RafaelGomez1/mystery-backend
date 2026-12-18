package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.shared.rest.participantRoleOfSeat
import mystery.game.backend.shared.rest.partCookieName
import org.springframework.security.core.Authentication
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

class ParticipantCookieAuthenticationConverter(
    routes: List<SeatRoute>,
) : ServerAuthenticationConverter {
    private val matchers = routes.flatMap { route -> route.methods.map { route to PathPatternParserServerWebExchangeMatcher(route.pattern, it) } }

    override fun convert(exchange: ServerWebExchange): Mono<Authentication> =
        Flux.fromIterable(matchers)
            .concatMap { (route, matcher) -> matcher.matches(exchange).filter { it.isMatch }.map { route to it } }
            .next()
            .flatMap { (route, match) ->
                val investigationId =
                    when (route.investigationSource) {
                        InvestigationSource.InPath -> match.variables[INVESTIGATION_ID_PARAMETER]?.toString()
                        InvestigationSource.InQuery -> exchange.request.queryParams.getFirst(INVESTIGATION_ID_PARAMETER)
                    }?.takeIf { it.isNotBlank() }
                val role = participantRoleOfSeat(exchange.request.queryParams.getFirst(SEAT_PARAMETER))
                val token =
                    if (investigationId == null || role == null) {
                        null
                    } else {
                        exchange.request.cookies.getFirst(partCookieName(investigationId, role))?.value?.takeIf { it.isNotBlank() }
                    }
                if (investigationId == null || role == null || token == null) {
                    Mono.empty()
                } else {
                    Mono.just<Authentication>(PartCredentials(investigationId, role, token))
                }
            }
}
