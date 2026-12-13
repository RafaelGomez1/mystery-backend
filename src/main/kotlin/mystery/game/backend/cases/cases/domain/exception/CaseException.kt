package mystery.game.backend.cases.cases.domain.exception

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CatalogueCaseId

sealed class CaseException(message: String) : RuntimeException(message)

class InvalidUserId(userId: String) : CaseException("Invalid user id: $userId")

class InvalidCatalogueCaseId(catalogueCaseId: String) : CaseException("Invalid catalogue case id: $catalogueCaseId")

class CaseNotFound(caseId: CaseId) : CaseException("Case not found: ${caseId.value}")

class InvalidCaseId(caseId: String) : CaseException("Invalid case id: $caseId")

class CatalogueCaseNotAvailable(catalogueCaseId: CatalogueCaseId) :
    CaseException("No live catalogue case has the id ${catalogueCaseId.value}")

class InvalidCaseContent(path: String) : CaseException("Invalid case content at $path")
