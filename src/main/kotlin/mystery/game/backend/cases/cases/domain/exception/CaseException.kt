package mystery.game.backend.cases.cases.domain.exception

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference

sealed class CaseException(message: String) : RuntimeException(message)

class InvalidUserId(userId: String) : CaseException("Invalid user id: $userId")

class InvalidCaseReference(caseReference: String) : CaseException("Invalid case reference: $caseReference")

class CaseNotFound(caseId: CaseId) : CaseException("Case not found: ${caseId.value}")

class InvalidCaseId(caseId: String) : CaseException("Invalid case id: $caseId")

class CatalogueCaseNotAvailable(caseReference: CaseReference) :
    CaseException("No live catalogue case has the reference ${caseReference.value}")

class InvalidCaseContent(path: String) : CaseException("Invalid case content at $path")
