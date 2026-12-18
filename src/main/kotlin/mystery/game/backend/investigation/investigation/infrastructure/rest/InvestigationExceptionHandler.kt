package mystery.game.backend.investigation.investigation.infrastructure.rest

import mystery.game.backend.infrastructure.contract.InvestigationErrorCode
import mystery.game.backend.infrastructure.contract.InvestigationErrorResponse
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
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
class InvestigationExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(InvestigationException::class)
    fun handle(e: InvestigationException): ResponseEntity<InvestigationErrorResponse> {
        log.warn("Investigation operation failed: {}", e.message)
        return when (e) {
            is InvalidInvestigationId ->
                respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id")
            is InvalidCaseId -> respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_CASE_ID, "Invalid case id")
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_USER_ID, "Invalid user id")
            is InvalidStageId -> respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_STAGE_ID, "Invalid stage id")
            is InvalidHintId -> respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_HINT_ID, "Invalid hint id")
            is InvalidCharacterId ->
                respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_CHARACTER_ID, "Invalid character id")
            is CharacterNotFound ->
                respond(HttpStatus.NOT_FOUND, InvestigationErrorCode.CHARACTER_NOT_FOUND, "Character not found")
            is CharacterAlreadyAccused ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.CHARACTER_ALREADY_ACCUSED, "The character was already accused")
            is StageNotFound -> respond(HttpStatus.NOT_FOUND, InvestigationErrorCode.STAGE_NOT_FOUND, "Stage not found")
            is HintNotFound -> respond(HttpStatus.NOT_FOUND, InvestigationErrorCode.HINT_NOT_FOUND, "Hint not found")
            is HintOutOfOrder ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.HINT_OUT_OF_ORDER, "The previous hint is not revealed yet")
            is StageNotCurrent ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.STAGE_NOT_CURRENT, "Stage is not the current stage")
            is SolutionNotRevealed ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.SOLUTION_NOT_REVEALED, "The solution of the stage is not revealed")
            is StageNotFinal ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.STAGE_NOT_FINAL, "The current stage is not the final stage")
            is InvestigationNotFinished ->
                respond(
                    HttpStatus.CONFLICT,
                    InvestigationErrorCode.INVESTIGATION_NOT_FINISHED,
                    "The investigation is not finished",
                )
            // STAGE_NOT_CURRENT stands in until D-state adds INTRO_NOT_FINISHED to the contract.
            is IntroNotFinished ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.STAGE_NOT_CURRENT, "The intro is not finished")
            is NoNextStage -> respond(HttpStatus.CONFLICT, InvestigationErrorCode.NO_NEXT_STAGE, "The stage is the last one")
            is InvalidDisplayCode ->
                respond(HttpStatus.BAD_REQUEST, InvestigationErrorCode.INVALID_DISPLAY_CODE, "Invalid display code")
            is DisplayCodeGenerationExhausted ->
                respond(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    InvestigationErrorCode.DISPLAY_CODE_GENERATION_EXHAUSTED,
                    "Could not generate a display code, retry later",
                )
            is CaseNotOwned -> respond(HttpStatus.NOT_FOUND, InvestigationErrorCode.CASE_NOT_FOUND, "Case not found")
            is CaseWithoutStages ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, InvestigationErrorCode.CASE_WITHOUT_STAGES, "Case has no stages")
            is InvestigationNotFound ->
                respond(HttpStatus.NOT_FOUND, InvestigationErrorCode.INVESTIGATION_NOT_FOUND, "Investigation not found")
            is InvestigationAlreadyCanceled ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.INVESTIGATION_ALREADY_CANCELED, "Investigation is already canceled")
            is InvestigationAlreadyFinished ->
                respond(HttpStatus.CONFLICT, InvestigationErrorCode.INVESTIGATION_ALREADY_FINISHED, "Investigation is already finished")
            is TransitionDateBeforeCurrentStatus ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    InvestigationErrorCode.TRANSITION_DATE_BEFORE_CURRENT_STATUS,
                    "Transition date is before the current status date",
                )
        }
    }

    private fun respond(
        status: HttpStatus,
        code: InvestigationErrorCode,
        error: String,
    ): ResponseEntity<InvestigationErrorResponse> =
        ResponseEntity.status(status).body(InvestigationErrorResponse(clock.now(), code, error))
}
