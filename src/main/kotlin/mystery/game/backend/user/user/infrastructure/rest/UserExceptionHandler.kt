package mystery.game.backend.user.user.infrastructure.rest

import mystery.game.backend.user.user.domain.exception.EmailAlreadyRegistered
import mystery.game.backend.user.user.domain.exception.InvalidUserId
import mystery.game.backend.user.user.domain.exception.MissingEmail
import mystery.game.backend.user.user.domain.exception.UserException
import mystery.game.backend.infrastructure.contract.UserErrorCode
import mystery.game.backend.infrastructure.contract.UserErrorResponse
import mystery.game.backend.shared.clock.Clock
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class UserExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(UserException::class)
    fun handle(e: UserException): ResponseEntity<UserErrorResponse> {
        log.warn("User operation failed: {}", e.message)
        return when (e) {
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, UserErrorCode.INVALID_USER_ID, "Invalid user id")
            is EmailAlreadyRegistered -> respond(HttpStatus.CONFLICT, UserErrorCode.EMAIL_ALREADY_REGISTERED, "Email already registered")
            is MissingEmail -> respond(HttpStatus.BAD_REQUEST, UserErrorCode.MISSING_EMAIL, "Email is required")
        }
    }

    private fun respond(
        status: HttpStatus,
        code: UserErrorCode,
        error: String,
    ): ResponseEntity<UserErrorResponse> = ResponseEntity.status(status).body(UserErrorResponse(clock.now(), code, error))
}
