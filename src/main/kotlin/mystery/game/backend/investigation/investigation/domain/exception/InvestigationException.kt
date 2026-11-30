package mystery.game.backend.investigation.investigation.domain.exception

import mystery.game.backend.investigation.investigation.domain.InvestigationId
import java.time.OffsetDateTime

sealed class InvestigationException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : InvestigationException("Invalid investigation id: $investigationId")

class InvalidCaseId(caseId: String) : InvestigationException("Invalid case id: $caseId")

class InvalidUserId(userId: String) : InvestigationException("Invalid user id: $userId")

class InvalidStageId(stageId: String) : InvestigationException("Invalid stage id: $stageId")

class InvalidDisplayCode(displayCode: String) : InvestigationException("Invalid display code: $displayCode")

class DisplayCodeGenerationExhausted(attempts: Int) :
    InvestigationException("Could not generate a unique display code after $attempts attempts")

class InvestigationNotFound(id: InvestigationId) : InvestigationException("Investigation not found: ${id.value}")

class InvestigationPaused(id: InvestigationId) : InvestigationException("Investigation is paused: ${id.value}")

class InvestigationAlreadyCanceled(id: InvestigationId) :
    InvestigationException("Investigation is already canceled: ${id.value}")

class InvestigationAlreadyFinished(id: InvestigationId) :
    InvestigationException("Investigation is already finished: ${id.value}")

class TransitionDateBeforeCurrentStatus(id: InvestigationId, at: OffsetDateTime, current: OffsetDateTime) :
    InvestigationException("Transition date $at is before the current state date $current of investigation ${id.value}")
