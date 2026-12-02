package mystery.game.backend.investigation.members.infrastructure.rest

import mystery.game.backend.infrastructure.contract.MemberErrorCode
import mystery.game.backend.infrastructure.contract.MemberErrorResponse
import mystery.game.backend.investigation.members.domain.exception.DetectiveNameGenerationExhausted
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.investigation.members.domain.exception.MemberException
import mystery.game.backend.investigation.members.domain.exception.MemberNotFound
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
class MemberExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(MemberException::class)
    fun handle(e: MemberException): ResponseEntity<MemberErrorResponse> {
        log.warn("Member operation failed: {}", e.message)
        return when (e) {
            is InvalidInvestigationId ->
                respond(HttpStatus.BAD_REQUEST, MemberErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id")
            is InvalidMemberId -> respond(HttpStatus.BAD_REQUEST, MemberErrorCode.INVALID_MEMBER_ID, "Invalid member id")
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, MemberErrorCode.INVALID_USER_ID, "Invalid user id")
            is InvestigationNotFound ->
                respond(HttpStatus.NOT_FOUND, MemberErrorCode.INVESTIGATION_NOT_FOUND, "Investigation not found")
            is InvestigationNotActive ->
                respond(HttpStatus.CONFLICT, MemberErrorCode.INVESTIGATION_NOT_ACTIVE, "Investigation is not active")
            is InvestigationNotJoinable ->
                respond(HttpStatus.NOT_FOUND, MemberErrorCode.INVESTIGATION_NOT_JOINABLE, "Investigation cannot be joined")
            is MemberNotFound -> respond(HttpStatus.NOT_FOUND, MemberErrorCode.MEMBER_NOT_FOUND, "Member not found")
            is DetectiveNameGenerationExhausted ->
                respond(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    MemberErrorCode.DETECTIVE_NAME_GENERATION_EXHAUSTED,
                    "Could not generate a detective name, retry later",
                )
        }
    }

    private fun respond(
        status: HttpStatus,
        code: MemberErrorCode,
        error: String,
    ): ResponseEntity<MemberErrorResponse> =
        ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(MemberErrorResponse(clock.now(), code, error))
}
