package mystery.game.backend.cases.cases.infrastructure.database

import kotlinx.coroutines.flow.toList
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria

class MongoCaseRepository(
    private val repository: JpaCaseRepository,
) : CaseRepository {
    override suspend fun save(case: Case) {
        repository.save(case.toDocument())
    }

    override suspend fun find(criteria: FindCaseCriteria): Case? =
        when (criteria) {
            is FindCaseCriteria.ByPurchaseId -> repository.findByPurchaseId(criteria.purchaseId.value.toString())
            is FindCaseCriteria.ById -> repository.findById(criteria.id.value.toString())
            is FindCaseCriteria.ByIdAndOwner ->
                repository.findById(criteria.id.value.toString())?.takeIf { it.ownerId == criteria.ownerId.value.toString() }
        }?.toDomain()

    override suspend fun search(criteria: SearchCasesCriteria): List<Case> =
        when (criteria) {
            is SearchCasesCriteria.ByOwner ->
                repository.findAllByOwnerIdOrderByPurchasedAtDescIdDesc(criteria.ownerId.value.toString()).toList()
        }.map { it.toDomain() }
}
