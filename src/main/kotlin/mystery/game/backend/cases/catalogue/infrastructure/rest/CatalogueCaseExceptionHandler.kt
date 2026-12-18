package mystery.game.backend.cases.catalogue.infrastructure.rest

import mystery.game.backend.cases.catalogue.domain.exception.CaseReferenceAlreadyTaken
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseException
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.catalogue.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.catalogue.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.catalogue.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.catalogue.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCurrency
import mystery.game.backend.cases.catalogue.domain.exception.InvalidPrice
import mystery.game.backend.cases.catalogue.domain.exception.IntroVideoNotStored
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.catalogue.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.infrastructure.contract.CatalogueCaseErrorCode
import mystery.game.backend.infrastructure.contract.CatalogueCaseErrorResponse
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
class CatalogueCaseExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(CatalogueCaseException::class)
    fun handle(e: CatalogueCaseException): ResponseEntity<CatalogueCaseErrorResponse> {
        log.warn("Catalogue case operation failed: {}", e.message)
        return when (e) {
            is InvalidCatalogueCaseId ->
                respond(HttpStatus.BAD_REQUEST, CatalogueCaseErrorCode.INVALID_CATALOGUE_CASE_ID, "Invalid catalogue case id")
            is InvalidPrice -> respond(HttpStatus.BAD_REQUEST, CatalogueCaseErrorCode.INVALID_PRICE, "Invalid price")
            is InvalidCurrency -> respond(HttpStatus.BAD_REQUEST, CatalogueCaseErrorCode.INVALID_CURRENCY, "Invalid currency")
            is InvalidCaseContent ->
                respond(HttpStatus.BAD_REQUEST, CatalogueCaseErrorCode.INVALID_CASE_CONTENT, "Invalid case content")
            is CatalogueCaseNotFound ->
                respond(HttpStatus.NOT_FOUND, CatalogueCaseErrorCode.CATALOGUE_CASE_NOT_FOUND, "Catalogue case not found")
            is DocumentTargetNotFound ->
                respond(HttpStatus.NOT_FOUND, CatalogueCaseErrorCode.DOCUMENT_TARGET_NOT_FOUND, "Document target not found")
            is IntroVideoNotStored ->
                respond(HttpStatus.CONFLICT, CatalogueCaseErrorCode.INTRO_VIDEO_NOT_STORED, "The intro video is not stored")
            is CaseReferenceAlreadyTaken ->
                respond(HttpStatus.CONFLICT, CatalogueCaseErrorCode.CASE_REFERENCE_ALREADY_TAKEN, "Case reference already taken")
            is CaseWithoutStages ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.CASE_WITHOUT_STAGES,
                    "A case needs at least one stage",
                )
            is CaseWithoutCharacters ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.CASE_WITHOUT_CHARACTERS,
                    "A case needs at least one character",
                )
            is CaseWithoutCulpritSelection ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.CASE_WITHOUT_CULPRIT_SELECTION,
                    "The last stage must be the culprit selection",
                )
            is DuplicateStageId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_STAGE_ID, "Duplicate stage id")
            is DuplicateStageNumber ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_STAGE_NUMBER, "Duplicate stage number")
            is StageNumbersNotConsecutive ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.STAGE_NUMBERS_NOT_CONSECUTIVE,
                    "Stage numbers must start at 1 and be consecutive",
                )
            is DuplicateCharacterId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_CHARACTER_ID, "Duplicate character id")
            is DuplicateHintId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_HINT_ID, "Duplicate hint id")
            is DuplicateHintNumber ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_HINT_NUMBER, "Duplicate hint number")
            is HintNumbersNotConsecutive ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.HINT_NUMBERS_NOT_CONSECUTIVE,
                    "Hint numbers must start at 1 and be consecutive",
                )
            is DuplicateEvidenceId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_EVIDENCE_ID, "Duplicate evidence id")
            is DuplicatePhoneEventId ->
                respond(HttpStatus.UNPROCESSABLE_CONTENT, CatalogueCaseErrorCode.DUPLICATE_PHONE_EVENT_ID, "Duplicate phone event id")
            is CulpritSelectionNotOnLastStage ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.CULPRIT_SELECTION_NOT_ON_LAST_STAGE,
                    "Culprit selection is only allowed on the last stage",
                )
            is CulpritNotACharacter ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.CULPRIT_NOT_A_CHARACTER,
                    "The culprit is not a character of the case",
                )
            is PhoneEventReferencesUnknownStage ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_STAGE,
                    "A phone event references an unknown stage",
                )
            is PhoneEventReferencesUnknownHint ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_HINT,
                    "A phone event references an unknown hint",
                )
            is PhoneEventReferencesUnknownCharacter ->
                respond(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    CatalogueCaseErrorCode.PHONE_EVENT_REFERENCES_UNKNOWN_CHARACTER,
                    "A phone event references an unknown character",
                )
        }
    }

    private fun respond(
        status: HttpStatus,
        code: CatalogueCaseErrorCode,
        error: String,
    ): ResponseEntity<CatalogueCaseErrorResponse> =
        ResponseEntity.status(status).body(CatalogueCaseErrorResponse(clock.now(), code, error))
}
