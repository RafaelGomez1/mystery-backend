package mystery.game.backend.investigation.phone.domain

import mystery.game.backend.shared.id.InvestigationId

interface PhoneRepository {
    suspend fun save(phone: Phone)

    suspend fun find(criteria: FindPhoneCriteria): Phone?
}

sealed interface FindPhoneCriteria {
    data class ByInvestigation(val investigationId: InvestigationId) : FindPhoneCriteria
}
