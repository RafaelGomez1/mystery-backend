package mystery.game.backend.investigation.events.infrastructure.rest

import mystery.game.backend.infrastructure.contract.InvestigationEventErrorCode
import mystery.game.backend.infrastructure.contract.InvestigationEventErrorResponse
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidHintId
import mystery.game.backend.investigation.events.domain.exception.InvalidHintNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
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
class InvestigationEventExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(InvestigationEventException::class)
    fun handle(e: InvestigationEventException): ResponseEntity<InvestigationEventErrorResponse> {
        log.warn("Investigation event operation failed: {}", e.message)
        return when (e) {
            is InvalidInvestigationId ->
                respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id")
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_USER_ID, "Invalid user id")
            is InvestigationNotFound ->
                respond(HttpStatus.NOT_FOUND, InvestigationEventErrorCode.INVESTIGATION_NOT_FOUND, "Investigation not found")
            is InvalidStageId -> respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_STAGE_ID, "Invalid stage id")
            is InvalidHintId -> respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_HINT_ID, "Invalid hint id")
            is InvalidHintNumber -> respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_HINT_NUMBER, "Invalid hint number")
            is InvalidSequenceNumber ->
                respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_SEQUENCE_NUMBER, "Invalid sequence number")
            is InvalidPageSize -> respond(HttpStatus.BAD_REQUEST, InvestigationEventErrorCode.INVALID_PAGE_SIZE, "Invalid page size")
            is EventSequenceAlreadyRecorded ->
                respond(
                    HttpStatus.CONFLICT,
                    InvestigationEventErrorCode.EVENT_SEQUENCE_ALREADY_RECORDED,
                    "Event sequence is already recorded",
                )
        }
    }

    private fun respond(
        status: HttpStatus,
        code: InvestigationEventErrorCode,
        error: String,
    ): ResponseEntity<InvestigationEventErrorResponse> =
        ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(InvestigationEventErrorResponse(clock.now(), code, error))
}
