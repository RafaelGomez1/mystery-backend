package mystery.game.backend.shared.security

import mystery.game.backend.infrastructure.contract.ErrorCode
import mystery.game.backend.infrastructure.contract.ErrorResponse
import mystery.game.backend.shared.clock.Clock
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import tools.jackson.databind.json.JsonMapper

class ForbiddenAccessDeniedHandler(
    private val clock: Clock,
    private val jsonMapper: JsonMapper,
) : ServerAccessDeniedHandler {
    override fun handle(
        exchange: ServerWebExchange,
        denied: AccessDeniedException,
    ): Mono<Void> {
        val response = exchange.response
        response.statusCode = HttpStatus.FORBIDDEN
        response.headers.contentType = MediaType.APPLICATION_JSON
        val body = jsonMapper.writeValueAsBytes(ErrorResponse(clock.now(), ErrorCode.FORBIDDEN, FORBIDDEN_MESSAGE))
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)))
    }

    private companion object {
        const val FORBIDDEN_MESSAGE = "Forbidden"
    }
}
