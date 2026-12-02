package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class FindCaseOutlineQueryHandler(
    repository: CaseRepository,
) {
    private val finder = CaseOutlineFinder(repository)

    suspend fun handle(query: FindCaseOutlineQuery): CaseOutlineView? {
        val caseId = CaseId.createOrElse(query.caseId) { InvalidCaseId(query.caseId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return finder(caseId, ownerId)
    }
}
