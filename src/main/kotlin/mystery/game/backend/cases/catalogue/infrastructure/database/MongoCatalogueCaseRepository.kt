package mystery.game.backend.cases.catalogue.infrastructure.database

import kotlinx.coroutines.flow.toList
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.ExistsCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria

private const val LIVE = "LIVE"
private const val DELETED = "DELETED"

class MongoCatalogueCaseRepository(
    private val repository: JpaCatalogueCaseRepository,
) : CatalogueCaseRepository {
    override suspend fun save(case: CatalogueCase) {
        repository.save(case.toDocument())
    }

    override suspend fun find(criteria: FindCatalogueCaseCriteria): CatalogueCase? =
        when (criteria) {
            is FindCatalogueCaseCriteria.ById ->
                repository.findById(criteria.id.value.toString())?.takeIf { it.availability != DELETED }
            is FindCatalogueCaseCriteria.LiveById ->
                repository.findById(criteria.id.value.toString())?.takeIf { it.availability == LIVE }
            is FindCatalogueCaseCriteria.ByIdIncludingDeleted -> repository.findById(criteria.id.value.toString())
            is FindCatalogueCaseCriteria.LiveByReference ->
                repository.findByCaseReferenceAndAvailability(criteria.caseReference.value, LIVE)
        }?.toDomain()

    override suspend fun search(criteria: SearchCatalogueCasesCriteria): List<CatalogueCase> =
        when (criteria) {
            is SearchCatalogueCasesCriteria.Live ->
                repository.findAllByAvailabilityOrderByLiveSinceDescIdAsc(LIVE).toList()
        }.map { it.toDomain() }

    override suspend fun exists(criteria: ExistsCatalogueCaseCriteria): Boolean =
        when (criteria) {
            is ExistsCatalogueCaseCriteria.ByReference -> repository.existsByCaseReference(criteria.caseReference.value)
        }
}
