package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.UserId

interface InvestigationRepository {
    suspend fun save(investigation: Investigation)

    suspend fun find(criteria: FindInvestigationCriteria): Investigation?

    suspend fun exists(criteria: ExistsInvestigationCriteria): Boolean
}

sealed interface FindInvestigationCriteria {
    data class ActiveByUserAndCase(val userId: UserId, val caseId: CaseId) : FindInvestigationCriteria
}

sealed interface ExistsInvestigationCriteria {
    data class ByDisplayCode(val displayCode: DisplayCode) : ExistsInvestigationCriteria
}
