package mystery.game.backend.investigation.investigation.application.findculprit

import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class FindCulpritQueryHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
) {
    private val finder = CulpritFinder(repository, caseRules)

    suspend fun handle(query: FindCulpritQuery): CulpritReveal {
        val id = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return finder(id, ownerId)
    }
}
