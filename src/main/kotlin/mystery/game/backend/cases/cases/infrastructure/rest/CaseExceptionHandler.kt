package mystery.game.backend.cases.cases.infrastructure.rest

import mystery.game.backend.cases.cases.domain.exception.CaseException
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.CatalogueCaseNotAvailable
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.infrastructure.contract.CaseErrorCode
import mystery.game.backend.infrastructure.contract.CaseErrorResponse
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
class CaseExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(CaseException::class)
    fun handle(e: CaseException): ResponseEntity<CaseErrorResponse> {
        log.warn("Case operation failed: {}", e.message)
        return when (e) {
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_USER_ID, "Invalid user id")
            is InvalidCaseId -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_CASE_ID, "Invalid case id")
            is InvalidCatalogueCaseId ->
                respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_CATALOGUE_CASE_ID, "Invalid catalogue case id")
            is InvalidCaseContent -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_CASE_CONTENT, "Invalid case content")
            is CaseNotFound -> respond(HttpStatus.NOT_FOUND, CaseErrorCode.CASE_NOT_FOUND, "Case not found")
            is CatalogueCaseNotAvailable ->
                respond(HttpStatus.NOT_FOUND, CaseErrorCode.CATALOGUE_CASE_NOT_FOUND, "Catalogue case not found")
        }
    }

    private fun respond(
        status: HttpStatus,
        code: CaseErrorCode,
        error: String,
    ): ResponseEntity<CaseErrorResponse> = ResponseEntity.status(status).body(CaseErrorResponse(clock.now(), code, error))
}
