package mystery.game.backend.shared.rest

import mystery.game.backend.shared.security.ParticipantRole
import org.springframework.http.ResponseCookie
import org.springframework.web.server.ServerWebExchange
import org.springframework.web.server.WebFilter
import org.springframework.web.server.WebFilterChain
import reactor.core.publisher.Mono
import java.time.Duration

private const val PART_COOKIE_ATTRIBUTE = "mystery.part-cookie"

private const val PART_COOKIE_PREFIX = "part-"

fun ParticipantRole.seatName(): String = name.lowercase()

fun participantRoleOfSeat(seat: String?): ParticipantRole? = ParticipantRole.entries.firstOrNull { it.seatName() == seat }

fun partCookieName(
    investigationId: String,
    role: ParticipantRole,
): String = "$PART_COOKIE_PREFIX${canonicalUuid(investigationId)}-${role.seatName()}"

private data class PartCookieValue(
    val investigationId: String,
    val role: ParticipantRole,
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
        ResponseCookie.from(partCookieName(value.investigationId, value.role), value.token)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Lax")
            .path(API_PREFIX)
            .maxAge(Duration.ofDays(1))
            .build()
}

suspend fun setPartCookie(
    investigationId: String,
    role: ParticipantRole,
    token: String,
) {
    currentExchange().attributes[PART_COOKIE_ATTRIBUTE] = PartCookieValue(investigationId, role, token)
}
