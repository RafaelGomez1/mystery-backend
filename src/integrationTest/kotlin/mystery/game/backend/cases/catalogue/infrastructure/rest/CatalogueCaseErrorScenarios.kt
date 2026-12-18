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
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import org.springframework.http.HttpStatus

data class CatalogueCaseErrorScenario(
    val exception: CatalogueCaseException,
    val status: HttpStatus,
    val code: String,
    val error: String,
)

object CatalogueCaseErrorScenarios {
    private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
    private const val EVIDENCE = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"

    val invalidCatalogueCaseId =
        CatalogueCaseErrorScenario(
            InvalidCatalogueCaseId("x"),
            HttpStatus.BAD_REQUEST,
            "INVALID_CATALOGUE_CASE_ID",
            "Invalid catalogue case id",
        )
    val catalogueCaseNotFound =
        CatalogueCaseErrorScenario(
            CatalogueCaseNotFound(CatalogueCaseIdMother.of(CATALOGUE_CASE_ID)),
            HttpStatus.NOT_FOUND,
            "CATALOGUE_CASE_NOT_FOUND",
            "Catalogue case not found",
        )
    val introVideoNotStored =
        CatalogueCaseErrorScenario(
            IntroVideoNotStored(CatalogueCaseIdMother.of(CATALOGUE_CASE_ID)),
            HttpStatus.CONFLICT,
            "INTRO_VIDEO_NOT_STORED",
            "The intro video is not stored",
        )
    val documentTargetNotFound =
        CatalogueCaseErrorScenario(
            DocumentTargetNotFound(CatalogueCaseIdMother.of(CATALOGUE_CASE_ID), "character"),
            HttpStatus.NOT_FOUND,
            "DOCUMENT_TARGET_NOT_FOUND",
            "Document target not found",
        )

    fun all(): List<CatalogueCaseErrorScenario> {
        val unprocessable = HttpStatus.UNPROCESSABLE_CONTENT
        val stage = StageIdMother.of("s1")
        val hint = HintIdMother.named("h1")
        val character = CharacterIdMother.of("c1")
        val event = PhoneEventIdMother.of("e1")
        return listOf(
            invalidCatalogueCaseId,
            catalogueCaseNotFound,
            documentTargetNotFound,
            introVideoNotStored,
            CatalogueCaseErrorScenario(InvalidPrice(0), HttpStatus.BAD_REQUEST, "INVALID_PRICE", "Invalid price"),
            CatalogueCaseErrorScenario(InvalidCurrency("x"), HttpStatus.BAD_REQUEST, "INVALID_CURRENCY", "Invalid currency"),
            CatalogueCaseErrorScenario(
                InvalidCaseContent("title"),
                HttpStatus.BAD_REQUEST,
                "INVALID_CASE_CONTENT",
                "Invalid case content",
            ),
            CatalogueCaseErrorScenario(
                CaseReferenceAlreadyTaken(),
                HttpStatus.CONFLICT,
                "CASE_REFERENCE_ALREADY_TAKEN",
                "Case reference already taken",
            ),
            CatalogueCaseErrorScenario(CaseWithoutStages(), unprocessable, "CASE_WITHOUT_STAGES", "A case needs at least one stage"),
            CatalogueCaseErrorScenario(
                CaseWithoutCharacters(),
                unprocessable,
                "CASE_WITHOUT_CHARACTERS",
                "A case needs at least one character",
            ),
            CatalogueCaseErrorScenario(
                CaseWithoutCulpritSelection(),
                unprocessable,
                "CASE_WITHOUT_CULPRIT_SELECTION",
                "The last stage must be the culprit selection",
            ),
            CatalogueCaseErrorScenario(DuplicateStageId(stage), unprocessable, "DUPLICATE_STAGE_ID", "Duplicate stage id"),
            CatalogueCaseErrorScenario(
                DuplicateStageNumber(StageNumberMother.of(1)),
                unprocessable,
                "DUPLICATE_STAGE_NUMBER",
                "Duplicate stage number",
            ),
            CatalogueCaseErrorScenario(
                StageNumbersNotConsecutive(),
                unprocessable,
                "STAGE_NUMBERS_NOT_CONSECUTIVE",
                "Stage numbers must start at 1 and be consecutive",
            ),
            CatalogueCaseErrorScenario(
                DuplicateCharacterId(character),
                unprocessable,
                "DUPLICATE_CHARACTER_ID",
                "Duplicate character id",
            ),
            CatalogueCaseErrorScenario(DuplicateHintId(stage, hint), unprocessable, "DUPLICATE_HINT_ID", "Duplicate hint id"),
            CatalogueCaseErrorScenario(
                DuplicateHintNumber(stage, HintNumberMother.of(1)),
                unprocessable,
                "DUPLICATE_HINT_NUMBER",
                "Duplicate hint number",
            ),
            CatalogueCaseErrorScenario(
                HintNumbersNotConsecutive(stage),
                unprocessable,
                "HINT_NUMBERS_NOT_CONSECUTIVE",
                "Hint numbers must start at 1 and be consecutive",
            ),
            CatalogueCaseErrorScenario(
                DuplicateEvidenceId(EvidenceIdMother.of(EVIDENCE), stage),
                unprocessable,
                "DUPLICATE_EVIDENCE_ID",
                "Duplicate evidence id",
            ),
            CatalogueCaseErrorScenario(
                DuplicatePhoneEventId(event),
                unprocessable,
                "DUPLICATE_PHONE_EVENT_ID",
                "Duplicate phone event id",
            ),
            CatalogueCaseErrorScenario(
                CulpritSelectionNotOnLastStage(stage),
                unprocessable,
                "CULPRIT_SELECTION_NOT_ON_LAST_STAGE",
                "Culprit selection is only allowed on the last stage",
            ),
            CatalogueCaseErrorScenario(
                CulpritNotACharacter(character),
                unprocessable,
                "CULPRIT_NOT_A_CHARACTER",
                "The culprit is not a character of the case",
            ),
            CatalogueCaseErrorScenario(
                PhoneEventReferencesUnknownStage(event, stage),
                unprocessable,
                "PHONE_EVENT_REFERENCES_UNKNOWN_STAGE",
                "A phone event references an unknown stage",
            ),
            CatalogueCaseErrorScenario(
                PhoneEventReferencesUnknownHint(event, stage, hint),
                unprocessable,
                "PHONE_EVENT_REFERENCES_UNKNOWN_HINT",
                "A phone event references an unknown hint",
            ),
            CatalogueCaseErrorScenario(
                PhoneEventReferencesUnknownCharacter(event, character),
                unprocessable,
                "PHONE_EVENT_REFERENCES_UNKNOWN_CHARACTER",
                "A phone event references an unknown character",
            ),
        )
    }
}
