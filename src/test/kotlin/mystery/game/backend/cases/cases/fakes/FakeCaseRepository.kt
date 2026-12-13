package mystery.game.backend.cases.cases.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria
import mystery.game.backend.shared.fakes.FakeRepository
import mystery.game.backend.shared.id.CaseId

class FakeCaseRepository :
    CaseRepository,
    FakeRepository<CaseId, Case> {
    override val elements = mutableMapOf<CaseId, Case>()
    override val errors = mutableListOf<Throwable>()

    private val saveErrors = mutableListOf<Throwable>()

    fun shouldFailOnSaveWith(error: Throwable) = saveErrors.add(error)

    override fun resetFake() {
        super<FakeRepository>.resetFake()
        saveErrors.clear()
    }

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(case: Case) {
        willFailWith {
            if (saveErrors.isNotEmpty()) throw saveErrors.removeFirst()
            elements.saveOrUpdate(case, case.id)
        }
    }

    override suspend fun find(criteria: FindCaseCriteria): Case? =
        willFailWith {
            when (criteria) {
                is FindCaseCriteria.ByOwnerAndCatalogueCase ->
                    elements.values.firstOrNull { it.ownerId == criteria.ownerId && it.catalogueCaseId == criteria.catalogueCaseId }
                is FindCaseCriteria.ByIdAndOwner -> elements[criteria.id]?.takeIf { it.ownerId == criteria.ownerId }
            }
        }

    override suspend fun search(criteria: SearchCasesCriteria): List<Case> =
        willFailWith {
            when (criteria) {
                is SearchCasesCriteria.ByOwner ->
                    elements.values.filter { it.ownerId == criteria.ownerId }.sortedWith(compareByDescending<Case> { it.purchasedAt }.thenByDescending { it.id.value.toString() })
            }
        }
}
