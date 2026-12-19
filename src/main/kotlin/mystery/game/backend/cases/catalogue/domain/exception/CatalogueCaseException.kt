package mystery.game.backend.cases.catalogue.domain.exception

import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed class CatalogueCaseException(message: String) : RuntimeException(message)

class InvalidCatalogueCaseId(catalogueCaseId: String) : CatalogueCaseException("Invalid catalogue case id: $catalogueCaseId")

class InvalidPrice(amountMinor: Long) : CatalogueCaseException("Invalid price amount: $amountMinor")

class InvalidCurrency(currency: String) : CatalogueCaseException("Invalid currency: $currency")

class CatalogueCaseNotFound(catalogueCaseId: CatalogueCaseId) :
    CatalogueCaseException("Catalogue case not found: ${catalogueCaseId.value}")

class CaseReferenceAlreadyTaken : CatalogueCaseException("No free case reference could be generated")

class DocumentTargetNotFound(catalogueCaseId: CatalogueCaseId, target: String) :
    CatalogueCaseException("Catalogue case ${catalogueCaseId.value} has no $target to attach a document to")

class InvalidCaseContent(path: String) : CatalogueCaseException("Invalid case content at $path")

class CaseWithoutStages : CatalogueCaseException("A case needs at least one stage")

class CaseWithoutCharacters : CatalogueCaseException("A case needs at least one character")

class DuplicateStageId(stage: StageId) : CatalogueCaseException("Duplicate stage id: ${stage.value}")

class DuplicateStageNumber(number: StageNumber) : CatalogueCaseException("Duplicate stage number: ${number.value}")

class StageNumbersNotConsecutive : CatalogueCaseException("The stage numbers of a case must be consecutive, starting at 1")

class DuplicateCharacterId(character: CharacterId) : CatalogueCaseException("Duplicate character id: ${character.value}")

class DuplicateHintId(stage: StageId, hint: HintId) :
    CatalogueCaseException("Duplicate hint id ${hint.value} in stage ${stage.value}")

class DuplicateHintNumber(stage: StageId, number: HintNumber) :
    CatalogueCaseException("Duplicate hint number ${number.value} in stage ${stage.value}")

class HintNumbersNotConsecutive(stage: StageId) :
    CatalogueCaseException("The hint numbers of stage ${stage.value} must be consecutive, starting at 1")

class DuplicateEvidenceId(evidence: EvidenceId, stage: StageId) :
    CatalogueCaseException("Duplicate evidence id ${evidence.value} in stage ${stage.value}")

class DuplicatePhoneEventId(event: PhoneEventId) : CatalogueCaseException("Duplicate phone event id: ${event.value}")

class CulpritSelectionNotOnLastStage(stage: StageId) :
    CatalogueCaseException("Culprit selection is only allowed on the last stage, not on stage ${stage.value}")

class CulpritNotACharacter(character: CharacterId) :
    CatalogueCaseException("The culprit is not a character of the case: ${character.value}")

class PhoneEventReferencesUnknownStage(event: PhoneEventId, stage: StageId) :
    CatalogueCaseException("Phone event ${event.value} references unknown stage ${stage.value}")

class PhoneEventReferencesUnknownHint(event: PhoneEventId, stage: StageId, hint: HintId) :
    CatalogueCaseException("Phone event ${event.value} references unknown hint ${hint.value} of stage ${stage.value}")

class PhoneEventReferencesUnknownCharacter(event: PhoneEventId, character: CharacterId) :
    CatalogueCaseException("Phone event ${event.value} references unknown character ${character.value}")

class CaseWithoutCulpritSelection : CatalogueCaseException("The last stage of a case must be the culprit selection")

class IntroVideoNotStored(catalogueCaseId: CatalogueCaseId) :
    CatalogueCaseException("The intro video of catalogue case ${catalogueCaseId.value} is not stored")
