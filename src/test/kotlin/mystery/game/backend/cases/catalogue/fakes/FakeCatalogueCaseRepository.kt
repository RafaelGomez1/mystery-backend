package mystery.game.backend.cases.catalogue.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.ExistsCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria
import mystery.game.backend.shared.fakes.FakeRepository

class FakeCatalogueCaseRepository :
    CatalogueCaseRepository,
    FakeRepository<CatalogueCaseId, CatalogueCase> {
    override val elements = mutableMapOf<CatalogueCaseId, CatalogueCase>()
    override val errors = mutableListOf<Throwable>()

    private val saveErrors = mutableListOf<Throwable>()

    fun shouldFailOnSaveWith(error: Throwable) = saveErrors.add(error)

    override fun resetFake() {
        super<FakeRepository>.resetFake()
        saveErrors.clear()
    }

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(case: CatalogueCase) {
        willFailWith {
            if (saveErrors.isNotEmpty()) throw saveErrors.removeFirst()
            elements.saveOrUpdate(case, case.id)
        }
    }

    override suspend fun find(criteria: FindCatalogueCaseCriteria): CatalogueCase? =
        willFailWith {
            when (criteria) {
                is FindCatalogueCaseCriteria.ById -> elements[criteria.id]?.takeUnless { it.availability is Availability.Deleted }
                is FindCatalogueCaseCriteria.LiveById -> elements[criteria.id]?.takeIf { it.availability is Availability.Live }
                is FindCatalogueCaseCriteria.ByIdIncludingDeleted -> elements[criteria.id]
                is FindCatalogueCaseCriteria.LiveByReference ->
                    elements.values.firstOrNull { it.caseReference == criteria.caseReference && it.availability is Availability.Live }
            }
        }

    override suspend fun search(criteria: SearchCatalogueCasesCriteria): List<CatalogueCase> =
        willFailWith {
            when (criteria) {
                is SearchCatalogueCasesCriteria.Live ->
                    elements.values
                        .filter { it.availability is Availability.Live }
                        .sortedWith(
                            compareByDescending<CatalogueCase> { (it.availability as Availability.Live).since }
                                .thenBy { it.id.value.toString() },
                        )
            }
        }

    override suspend fun exists(criteria: ExistsCatalogueCaseCriteria): Boolean =
        willFailWith {
            when (criteria) {
                is ExistsCatalogueCaseCriteria.ByReference -> elements.values.any { it.caseReference == criteria.caseReference }
            }
        }
}
