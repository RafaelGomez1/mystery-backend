package mystery.game.backend.investigation.phone.infrastructure.rest

import mystery.game.backend.infrastructure.contract.PhoneErrorCode
import mystery.game.backend.infrastructure.contract.PhoneErrorResponse
import mystery.game.backend.investigation.phone.domain.exception.CaseNotFound
import mystery.game.backend.investigation.phone.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.InvalidUserId
import mystery.game.backend.investigation.phone.domain.exception.PhoneException
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.shared.clock.Clock
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class PhoneExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(PhoneException::class)
    fun handle(e: PhoneException): ResponseEntity<PhoneErrorResponse> {
        log.warn("Phone operation failed: {}", e.message)
        return when (e) {
            is InvalidInvestigationId ->
                respond(HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id")
            is PhoneNotFound -> respond(HttpStatus.NOT_FOUND, PhoneErrorCode.PHONE_NOT_FOUND, "Phone not found")
            is InvalidPhoneEntryNumber ->
                respond(HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_PHONE_ENTRY_NUMBER, "Invalid phone entry number")
            is InvalidPageSize -> respond(HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_PAGE_SIZE, "Invalid page size")
            is InvalidCaseId -> respond(HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_CASE_ID, "Invalid case id")
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_USER_ID, "Invalid user id")
            is CaseNotFound -> respond(HttpStatus.NOT_FOUND, PhoneErrorCode.CASE_NOT_FOUND, "Case not found")
        }
    }

    private fun respond(
        status: HttpStatus,
        code: PhoneErrorCode,
        error: String,
    ): ResponseEntity<PhoneErrorResponse> =
        ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(PhoneErrorResponse(clock.now(), code, error))
}
