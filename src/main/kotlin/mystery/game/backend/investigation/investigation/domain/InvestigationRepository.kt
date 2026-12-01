package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.UserId

interface InvestigationRepository {
    suspend fun save(investigation: Investigation)

    suspend fun find(criteria: FindInvestigationCriteria): Investigation?
}

sealed interface FindInvestigationCriteria {
    data class ByDisplayCode(val displayCode: DisplayCode) : FindInvestigationCriteria

    data class ActiveByUserAndCase(val userId: UserId, val caseId: CaseId) : FindInvestigationCriteria
}
