package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

interface InvestigationRepository {
    suspend fun save(investigation: Investigation)

    suspend fun find(criteria: FindInvestigationCriteria): Investigation?

    suspend fun exists(criteria: ExistsInvestigationCriteria): Boolean
}

sealed interface FindInvestigationCriteria {
    data class ById(val id: InvestigationId) : FindInvestigationCriteria

    data class ByIdAndOwner(val id: InvestigationId, val userId: UserId) : FindInvestigationCriteria

    data class ActiveByUserAndCase(val userId: UserId, val caseId: CaseId) : FindInvestigationCriteria

    data class ActiveByDisplayCode(val displayCode: DisplayCode) : FindInvestigationCriteria
}

sealed interface ExistsInvestigationCriteria {
    data class ByDisplayCode(val displayCode: DisplayCode) : ExistsInvestigationCriteria
}
