package mystery.game.backend.cases.catalogue.domain

import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CatalogueCaseId

interface CatalogueCaseRepository {
    suspend fun save(case: CatalogueCase)

    suspend fun find(criteria: FindCatalogueCaseCriteria): CatalogueCase?

    suspend fun search(criteria: SearchCatalogueCasesCriteria): List<CatalogueCase>

    suspend fun exists(criteria: ExistsCatalogueCaseCriteria): Boolean
}

sealed interface FindCatalogueCaseCriteria {
    data class ById(val id: CatalogueCaseId) : FindCatalogueCaseCriteria

    data class ByIdIncludingDeleted(val id: CatalogueCaseId) : FindCatalogueCaseCriteria

    data class LiveById(val id: CatalogueCaseId) : FindCatalogueCaseCriteria

    data class LiveByReference(val caseReference: CaseReference) : FindCatalogueCaseCriteria
}

sealed interface SearchCatalogueCasesCriteria {
    data object Live : SearchCatalogueCasesCriteria
}

sealed interface ExistsCatalogueCaseCriteria {
    data class ByReference(val caseReference: CaseReference) : ExistsCatalogueCaseCriteria
}
