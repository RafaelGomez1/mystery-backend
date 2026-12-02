package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.infrastructure.contract.ErrorCode
import mystery.game.backend.infrastructure.contract.ErrorResponse
import mystery.game.backend.shared.clock.Clock
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.AuthenticationServiceException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.server.ServerAuthenticationEntryPoint
import org.springframework.security.web.server.WebFilterExchange
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler
import reactor.core.publisher.Mono
import tools.jackson.databind.json.JsonMapper

class ParticipantAuthenticationFailureHandler(
    private val unauthorized: ServerAuthenticationEntryPoint,
    private val clock: Clock,
    private val jsonMapper: JsonMapper,
) : ServerAuthenticationFailureHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun onAuthenticationFailure(
        webFilterExchange: WebFilterExchange,
        exception: AuthenticationException,
    ): Mono<Void> {
        val exchange = webFilterExchange.exchange
        if (exception !is AuthenticationServiceException) return unauthorized.commence(exchange, exception)
        log.error("Checking the seat of a participant failed", exception.cause ?: exception)
        val response = exchange.response
        response.statusCode = HttpStatus.INTERNAL_SERVER_ERROR
        response.headers.contentType = MediaType.APPLICATION_JSON
        val body = jsonMapper.writeValueAsBytes(ErrorResponse(clock.now(), ErrorCode.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE))
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)))
    }

    private companion object {
        const val UNEXPECTED_ERROR_MESSAGE = "Unexpected error"
    }
}
