package mystery.game.backend.investigation.investigation.domain.port

import mystery.game.backend.investigation.investigation.domain.CaseId
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationId
import mystery.game.backend.shared.id.UserId

interface InvestigationRepository {
    suspend fun save(investigation: Investigation)

    suspend fun find(criteria: FindInvestigationCriteria): Investigation?

    suspend fun search(criteria: SearchInvestigationsCriteria): List<Investigation>
}

sealed interface FindInvestigationCriteria {
    data class ById(val id: InvestigationId) : FindInvestigationCriteria
}

sealed interface SearchInvestigationsCriteria {
    data class ByCase(val caseId: CaseId) : SearchInvestigationsCriteria

    data class ByUser(val userId: UserId) : SearchInvestigationsCriteria
}
