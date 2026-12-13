package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.UserId

interface CaseRepository {
    suspend fun save(case: Case)

    suspend fun find(criteria: FindCaseCriteria): Case?

    suspend fun search(criteria: SearchCasesCriteria): List<Case>
}

sealed interface FindCaseCriteria {
    data class ByOwnerAndCatalogueCase(val ownerId: UserId, val catalogueCaseId: CatalogueCaseId) : FindCaseCriteria

    data class ByIdAndOwner(val id: CaseId, val ownerId: UserId) : FindCaseCriteria
}

sealed interface SearchCasesCriteria {
    data class ByOwner(val ownerId: UserId) : SearchCasesCriteria
}
