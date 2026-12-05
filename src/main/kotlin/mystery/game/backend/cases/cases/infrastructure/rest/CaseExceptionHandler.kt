package mystery.game.backend.cases.cases.infrastructure.rest

import mystery.game.backend.infrastructure.contract.CaseErrorCode
import mystery.game.backend.infrastructure.contract.CaseErrorResponse
import mystery.game.backend.cases.cases.domain.exception.CasePurchaseConflict
import mystery.game.backend.cases.cases.domain.exception.CaseException
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.cases.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.cases.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.cases.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.cases.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.cases.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.cases.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.cases.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchasedAt
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.cases.domain.exception.PurchaseDateInTheFuture
import mystery.game.backend.cases.cases.domain.exception.StageNumbersNotConsecutive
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
            is InvalidPurchaseId -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_PURCHASE_ID, "Invalid purchase id")
            is InvalidCaseReference ->
                respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_CASE_REFERENCE, "Invalid case reference")
            is InvalidPurchasedAt -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_PURCHASED_AT, "Invalid purchase date")
            is InvalidCaseContent -> respond(HttpStatus.BAD_REQUEST, CaseErrorCode.INVALID_CASE_CONTENT, "Invalid case content")
            is CaseNotFound -> respond(HttpStatus.NOT_FOUND, CaseErrorCode.CASE_NOT_FOUND, "Case not found")
            is DocumentTargetNotFound ->
                respond(HttpStatus.NOT_FOUND, CaseErrorCode.DOCUMENT_TARGET_NOT_FOUND, "Document target not found")
            is CasePurchaseConflict ->
                respond(HttpStatus.CONFLICT, CaseErrorCode.CASE_PURCHASE_CONFLICT, "Purchase already belongs to another user")
            is PurchaseDateInTheFuture ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.PURCHASE_DATE_IN_THE_FUTURE,
                    "Purchase date is in the future",
                )
            is CaseWithoutStages ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.CASE_WITHOUT_STAGES, "A case needs at least one stage")
            is CaseWithoutCharacters ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.CASE_WITHOUT_CHARACTERS,
                    "A case needs at least one character",
                )
            is CaseWithoutCulpritSelection ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.CASE_WITHOUT_CULPRIT_SELECTION,
                    "The last stage must be the culprit selection",
                )
            is DuplicateStageId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_STAGE_ID, "Duplicate stage id")
            is DuplicateStageNumber ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_STAGE_NUMBER, "Duplicate stage number")
            is StageNumbersNotConsecutive ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.STAGE_NUMBERS_NOT_CONSECUTIVE,
                    "Stage numbers must start at 1 and be consecutive",
                )
            is DuplicateCharacterId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_CHARACTER_ID, "Duplicate character id")
            is DuplicateHintId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_HINT_ID, "Duplicate hint id")
            is DuplicateHintNumber ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_HINT_NUMBER, "Duplicate hint number")
            is HintNumbersNotConsecutive ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.HINT_NUMBERS_NOT_CONSECUTIVE,
                    "Hint numbers must start at 1 and be consecutive",
                )
            is DuplicateEvidenceId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_EVIDENCE_ID, "Duplicate evidence id")
            is DuplicatePhoneEventId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CaseErrorCode.DUPLICATE_PHONE_EVENT_ID, "Duplicate phone event id")
            is CulpritSelectionNotOnLastStage ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.CULPRIT_SELECTION_NOT_ON_LAST_STAGE,
                    "Culprit selection is only allowed on the last stage",
                )
            is CulpritNotACharacter ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.CULPRIT_NOT_A_CHARACTER,
                    "The culprit is not a character of the case",
                )
            is PhoneEventReferencesUnknownStage ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_STAGE,
                    "A phone event references an unknown stage",
                )
            is PhoneEventReferencesUnknownHint ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_HINT,
                    "A phone event references an unknown hint",
                )
            is PhoneEventReferencesUnknownCharacter ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_CHARACTER,
                    "A phone event references an unknown character",
                )
        }
    }

    private fun respond(
        status: HttpStatus,
        code: CaseErrorCode,
        error: String,
    ): ResponseEntity<CaseErrorResponse> = ResponseEntity.status(status).body(CaseErrorResponse(clock.now(), code, error))
}
