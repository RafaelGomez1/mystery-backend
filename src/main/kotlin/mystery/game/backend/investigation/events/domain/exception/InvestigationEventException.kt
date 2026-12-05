package mystery.game.backend.investigation.events.domain.exception

import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.shared.id.InvestigationId

sealed class InvestigationEventException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) :
    InvestigationEventException("Invalid investigation id: $investigationId")

class InvalidUserId(userId: String) : InvestigationEventException("Invalid user id: $userId")

class InvestigationNotFound(investigationId: InvestigationId) :
    InvestigationEventException("Investigation ${investigationId.value} not found for the caller")

class InvalidStageId(stageId: String) : InvestigationEventException("Invalid stage id: $stageId")

class InvalidHintId(hintId: String) : InvestigationEventException("Invalid hint id: $hintId")

class InvalidHintNumber(hintNumber: Int) : InvestigationEventException("Invalid hint number: $hintNumber")

class InvalidSequenceNumber(sequence: Long) : InvestigationEventException("Invalid sequence number: $sequence")

class InvalidPageSize(pageSize: Int) : InvestigationEventException("Invalid page size: $pageSize")

class EventSequenceAlreadyRecorded(investigationId: InvestigationId, sequence: SequenceNumber) :
    InvestigationEventException("Event ${sequence.value} of investigation ${investigationId.value} is already recorded")
