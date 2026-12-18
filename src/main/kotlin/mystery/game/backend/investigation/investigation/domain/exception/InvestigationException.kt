package mystery.game.backend.investigation.investigation.domain.exception

import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime

sealed class InvestigationException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : InvestigationException("Invalid investigation id: $investigationId")

class InvalidCaseId(caseId: String) : InvestigationException("Invalid case id: $caseId")

class InvalidUserId(userId: String) : InvestigationException("Invalid user id: $userId")

class InvalidStageId(stageId: String) : InvestigationException("Invalid stage id: $stageId")

class InvalidHintId(hintId: String) : InvestigationException("Invalid hint id: $hintId")

class InvalidDisplayCode(displayCode: String) : InvestigationException("Invalid display code: $displayCode")

class DisplayCodeGenerationExhausted(attempts: Int) :
    InvestigationException("Could not generate a unique display code after $attempts attempts")

class InvestigationNotFound(id: InvestigationId) : InvestigationException("Investigation not found: ${id.value}")

class InvestigationAlreadyCanceled(id: InvestigationId) :
    InvestigationException("Investigation is already canceled: ${id.value}")

class InvestigationAlreadyFinished(id: InvestigationId) :
    InvestigationException("Investigation is already finished: ${id.value}")

class TransitionDateBeforeCurrentStatus(id: InvestigationId, at: OffsetDateTime, current: OffsetDateTime) :
    InvestigationException("Transition date $at is before the current state date $current of investigation ${id.value}")

class CaseNotOwned(caseId: CaseId, userId: UserId) :
    InvestigationException("Case ${caseId.value} is unknown or not owned by user ${userId.value}")

class CaseWithoutStages(caseId: CaseId) : InvestigationException("Case ${caseId.value} has no stages")

class StageNotFound(caseId: CaseId, stage: StageId) :
    InvestigationException("Stage ${stage.value} does not exist in case ${caseId.value}")

class HintNotFound(stage: StageId, hint: HintId) :
    InvestigationException("Hint ${hint.value} does not exist in stage ${stage.value}")

class HintOutOfOrder(id: InvestigationId, hint: HintId) :
    InvestigationException("Hint ${hint.value} of investigation ${id.value} was requested before the hint that precedes it")

class StageNotCurrent(id: InvestigationId, stage: StageId) :
    InvestigationException("Stage ${stage.value} is not the current stage of investigation ${id.value}")

class SolutionNotRevealed(id: InvestigationId, stage: StageId) :
    InvestigationException("Solution of stage ${stage.value} is not revealed yet in investigation ${id.value}")

class NoNextStage(stage: StageId) : InvestigationException("Stage ${stage.value} is the last stage of the case")

class StageNotFinal(id: InvestigationId, stage: StageId) :
    InvestigationException("Stage ${stage.value} is not the final stage of investigation ${id.value}")

class CharacterNotFound(characterId: CharacterId) :
    InvestigationException("Character ${characterId.value} does not exist in the case")

class CharacterAlreadyAccused(id: InvestigationId, characterId: CharacterId) :
    InvestigationException("Character ${characterId.value} was already accused in investigation ${id.value}")

class InvalidCharacterId(characterId: String) : InvestigationException("Invalid character id: $characterId")

class InvestigationNotFinished(id: InvestigationId) :
    InvestigationException("Investigation ${id.value} is not finished")

class IntroNotFinished(id: InvestigationId) :
    InvestigationException("Intro of investigation ${id.value} is not finished")
