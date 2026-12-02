package mystery.game.backend.shared.rest

import org.springframework.http.ResponseCookie
import org.springframework.web.server.ServerWebExchange
import org.springframework.web.server.WebFilter
import org.springframework.web.server.WebFilterChain
import reactor.core.publisher.Mono
import java.time.Duration

private const val PART_COOKIE_ATTRIBUTE = "mystery.part-cookie"

private const val PART_COOKIE_PREFIX = "part-"

fun partCookieName(investigationId: String): String = "$PART_COOKIE_PREFIX${canonicalUuid(investigationId)}"

private data class PartCookieValue(
    val investigationId: String,
    val token: String,
)

class PartCookieFilter(
    private val secure: Boolean,
) : WebFilter {
    override fun filter(
        exchange: ServerWebExchange,
        chain: WebFilterChain,
    ): Mono<Void> {
        exchange.response.beforeCommit {
            Mono.fromRunnable {
                exchange.getAttribute<PartCookieValue>(PART_COOKIE_ATTRIBUTE)?.let { exchange.response.addCookie(partCookie(it)) }
            }
        }
        return chain.filter(exchange)
    }

    private fun partCookie(value: PartCookieValue): ResponseCookie =
        ResponseCookie.from(partCookieName(value.investigationId), value.token)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Lax")
            .path("$API_PREFIX/investigations/${canonicalUuid(value.investigationId)}")
            .maxAge(Duration.ofDays(1))
            .build()
}

suspend fun setPartCookie(
    investigationId: String,
    token: String,
) {
    currentExchange().attributes[PART_COOKIE_ATTRIBUTE] = PartCookieValue(investigationId, token)
}
