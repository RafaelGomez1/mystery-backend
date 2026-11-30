package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.UserId

interface InvestigationRepository {
    suspend fun save(investigation: Investigation)

    suspend fun find(criteria: FindInvestigationCriteria): Investigation?

    suspend fun search(criteria: SearchInvestigationsCriteria): List<Investigation>
}

sealed interface FindInvestigationCriteria {
    data class ById(val id: InvestigationId) : FindInvestigationCriteria

    data class ByDisplayCode(val displayCode: DisplayCode) : FindInvestigationCriteria

    data class ActiveByUserAndCase(val userId: UserId, val caseId: CaseId) : FindInvestigationCriteria
}

sealed interface SearchInvestigationsCriteria {
    data class ByCase(val caseId: CaseId) : SearchInvestigationsCriteria

    data class ByUser(val userId: UserId) : SearchInvestigationsCriteria
}
