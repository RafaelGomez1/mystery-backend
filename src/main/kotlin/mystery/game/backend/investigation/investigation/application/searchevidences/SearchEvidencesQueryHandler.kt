package mystery.game.backend.investigation.investigation.application.searchevidences

import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.EvidenceUrls
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class SearchEvidencesQueryHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
    evidenceUrls: EvidenceUrls,
) {
    private val searcher = EvidenceSearcher(repository, caseRules, evidenceUrls)

    suspend fun handle(query: SearchEvidencesQuery): List<EvidenceView> {
        val id = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return searcher(id, ownerId)
    }
}
