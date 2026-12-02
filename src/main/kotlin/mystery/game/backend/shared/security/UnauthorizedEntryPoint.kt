package mystery.game.backend.shared.security

import mystery.game.backend.infrastructure.contract.ErrorCode
import mystery.game.backend.infrastructure.contract.ErrorResponse
import mystery.game.backend.shared.clock.Clock
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.server.ServerAuthenticationEntryPoint
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import tools.jackson.databind.json.JsonMapper

class UnauthorizedEntryPoint(
    private val clock: Clock,
    private val jsonMapper: JsonMapper,
) : ServerAuthenticationEntryPoint {
    override fun commence(
        exchange: ServerWebExchange,
        ex: AuthenticationException,
    ): Mono<Void> {
        val response = exchange.response
        response.statusCode = HttpStatus.UNAUTHORIZED
        response.headers.contentType = MediaType.APPLICATION_JSON
        response.headers.set(HttpHeaders.WWW_AUTHENTICATE, BEARER_CHALLENGE)
        val body = jsonMapper.writeValueAsBytes(ErrorResponse(clock.now(), ErrorCode.UNAUTHORIZED, UNAUTHORIZED_MESSAGE))
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)))
    }

    private companion object {
        const val BEARER_CHALLENGE = "Bearer"
        const val UNAUTHORIZED_MESSAGE = "Unauthorized"
    }
}
