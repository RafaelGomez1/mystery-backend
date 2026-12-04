package mystery.game.backend.shared.rest

import jakarta.validation.ConstraintViolationException
import mystery.game.backend.infrastructure.contract.ErrorCode
import mystery.game.backend.infrastructure.contract.ErrorResponse
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.security.InvalidIdTokenException
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.core.io.buffer.DataBufferLimitException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.server.ResponseStatusException
import java.util.concurrent.CancellationException

@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class GlobalExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ResponseStatusException::class)
    fun handleRequestFailure(e: ResponseStatusException): ResponseEntity<ErrorResponse> {
        if (!e.statusCode.is4xxClientError) return handleUnexpected(e)
        log.warn("Request rejected: {}", e.message)
        return respond(e.statusCode, ErrorCode.INVALID_REQUEST, INVALID_REQUEST_MESSAGE)
    }

    @ExceptionHandler(DataBufferLimitException::class)
    fun handleBodyTooLarge(e: DataBufferLimitException): ResponseEntity<ErrorResponse> {
        log.warn("Request rejected: {}", e.message)
        return respond(HttpStatus.CONTENT_TOO_LARGE, ErrorCode.INVALID_REQUEST, INVALID_REQUEST_MESSAGE)
    }

    @ExceptionHandler(InvalidIdTokenException::class)
    fun handleInvalidIdToken(e: InvalidIdTokenException): ResponseEntity<ErrorResponse> {
        log.warn("Request rejected: {}", e.message)
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .header(HttpHeaders.WWW_AUTHENTICATE, BEARER_CHALLENGE)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ErrorResponse(clock.now(), ErrorCode.UNAUTHORIZED, UNAUTHORIZED_MESSAGE))
    }

    @ExceptionHandler(CancellationException::class)
    fun handleCancellation(e: CancellationException): ResponseEntity<ErrorResponse> {
        log.debug("Request cancelled", e)
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE)
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(e: ConstraintViolationException): ResponseEntity<ErrorResponse> {
        log.warn("Request rejected: {}", e.message)
        return respond(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST, INVALID_REQUEST_MESSAGE)
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(e: Exception): ResponseEntity<ErrorResponse> {
        log.error("Unexpected error", e)
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR_MESSAGE)
    }

    private fun respond(
        status: HttpStatusCode,
        code: ErrorCode,
        error: String,
    ): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(ErrorResponse(clock.now(), code, error))

    private companion object {
        const val INVALID_REQUEST_MESSAGE = "Invalid request"
        const val UNEXPECTED_ERROR_MESSAGE = "Unexpected error"
        const val UNAUTHORIZED_MESSAGE = "Unauthorized"
        const val BEARER_CHALLENGE = "Bearer"
    }
}
