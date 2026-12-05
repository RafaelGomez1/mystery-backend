package mystery.game.backend.cases.cases.domain.exception

import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.EvidenceId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.cases.cases.domain.PhoneEventId
import mystery.game.backend.cases.cases.domain.PurchaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed class CaseException(message: String) : RuntimeException(message)

class InvalidUserId(userId: String) : CaseException("Invalid user id: $userId")

class InvalidPurchaseId(purchaseId: String) : CaseException("Invalid purchase id: $purchaseId")

class InvalidCaseReference(caseReference: String) : CaseException("Invalid case reference: $caseReference")

class InvalidPurchasedAt(purchasedAt: String) : CaseException("Invalid purchase date: $purchasedAt")

class InvalidCaseContent(path: String) : CaseException("Invalid case content at $path")

class PurchaseDateInTheFuture(purchaseId: PurchaseId) :
    CaseException("Purchase date is in the future for purchase ${purchaseId.value}")

class CasePurchaseConflict(purchaseId: PurchaseId) :
    CaseException("Purchase ${purchaseId.value} already belongs to another user")

class CaseWithoutStages : CaseException("A case needs at least one stage")

class CaseWithoutCharacters : CaseException("A case needs at least one character")

class DuplicateStageId(stage: StageId) : CaseException("Duplicate stage id: ${stage.value}")

class DuplicateStageNumber(number: StageNumber) : CaseException("Duplicate stage number: ${number.value}")

class StageNumbersNotConsecutive : CaseException("The stage numbers of a case must be consecutive, starting at 1")

class DuplicateCharacterId(character: CharacterId) : CaseException("Duplicate character id: ${character.value}")

class DuplicateHintId(stage: StageId, hint: HintId) :
    CaseException("Duplicate hint id ${hint.value} in stage ${stage.value}")

class DuplicateHintNumber(stage: StageId, number: HintNumber) :
    CaseException("Duplicate hint number ${number.value} in stage ${stage.value}")

class HintNumbersNotConsecutive(stage: StageId) :
    CaseException("The hint numbers of stage ${stage.value} must be consecutive, starting at 1")

class DuplicateEvidenceId(evidence: EvidenceId, stage: StageId) :
    CaseException("Duplicate evidence id ${evidence.value} in stage ${stage.value}")

class DuplicatePhoneEventId(event: PhoneEventId) : CaseException("Duplicate phone event id: ${event.value}")

class CulpritSelectionNotOnLastStage(stage: StageId) :
    CaseException("Culprit selection is only allowed on the last stage, not on stage ${stage.value}")

class CulpritNotACharacter(character: CharacterId) :
    CaseException("The culprit is not a character of the case: ${character.value}")

class PhoneEventReferencesUnknownStage(event: PhoneEventId, stage: StageId) :
    CaseException("Phone event ${event.value} references unknown stage ${stage.value}")

class PhoneEventReferencesUnknownHint(event: PhoneEventId, stage: StageId, hint: HintId) :
    CaseException("Phone event ${event.value} references unknown hint ${hint.value} of stage ${stage.value}")

class PhoneEventReferencesUnknownCharacter(event: PhoneEventId, character: CharacterId) :
    CaseException("Phone event ${event.value} references unknown character ${character.value}")

class CaseWithoutCulpritSelection : CaseException("The last stage of a case must be the culprit selection")

class CaseNotFound(caseId: CaseId) : CaseException("Case not found: ${caseId.value}")

class InvalidCaseId(caseId: String) : CaseException("Invalid case id: $caseId")

class DocumentTargetNotFound(caseId: CaseId, target: String) :
    CaseException("Case ${caseId.value} has no $target to attach a document to")
