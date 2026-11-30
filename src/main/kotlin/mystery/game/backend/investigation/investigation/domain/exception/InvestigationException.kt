package mystery.game.backend.investigation.investigation.domain.exception

import mystery.game.backend.investigation.investigation.domain.InvestigationId

sealed class InvestigationException(message: String) : RuntimeException(message)

class InvalidInvestigationId(raw: String) : InvestigationException("Invalid investigation id: $raw")

class InvalidCaseId(raw: String) : InvestigationException("Invalid case id: $raw")

class InvalidUserId(raw: String) : InvestigationException("Invalid user id: $raw")

class InvalidStageId(raw: String) : InvestigationException("Invalid stage id: $raw")

class InvestigationNotFound(id: InvestigationId) : InvestigationException("Investigation not found: ${id.value}")

class InvestigationPaused(id: InvestigationId) : InvestigationException("Investigation is paused: ${id.value}")

class InvestigationAlreadyCanceled(id: InvestigationId) :
    InvestigationException("Investigation is already canceled: ${id.value}")

class InvestigationAlreadyFinished(id: InvestigationId) :
    InvestigationException("Investigation is already finished: ${id.value}")
