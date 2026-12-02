package mystery.game.backend.shared.rest

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.http.HttpStatus
import org.springframework.web.server.ServerWebExchange
import org.springframework.web.server.WebFilter
import org.springframework.web.server.WebFilterChain
import reactor.core.publisher.Mono

private const val EXCHANGE_KEY = "mystery.current-exchange"

class CurrentExchangeFilter : WebFilter {
    override fun filter(
        exchange: ServerWebExchange,
        chain: WebFilterChain,
    ): Mono<Void> = chain.filter(exchange).contextWrite { it.put(EXCHANGE_KEY, exchange) }
}

suspend fun currentExchange(): ServerWebExchange =
    Mono.deferContextual { context -> Mono.just(context.get<ServerWebExchange>(EXCHANGE_KEY)) }.awaitSingle()

suspend fun respondWithStatus(status: HttpStatus) {
    val response = currentExchange().response
    response.beforeCommit { Mono.fromRunnable { response.statusCode = status } }
}
