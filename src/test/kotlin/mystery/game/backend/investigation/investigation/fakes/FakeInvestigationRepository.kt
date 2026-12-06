package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.shared.id.InvestigationId
import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.investigation.domain.ExistsInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.fakes.FakeRepository

class FakeInvestigationRepository :
    InvestigationRepository,
    FakeRepository<InvestigationId, Investigation> {
    override val elements = mutableMapOf<InvestigationId, Investigation>()
    override val errors = mutableListOf<Throwable>()
    private val saveErrors = mutableListOf<Throwable>()

    fun shouldFailOnSaveWith(error: Throwable) = saveErrors.add(error)

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override fun resetFake() {
        super<FakeRepository>.resetFake()
        saveErrors.clear()
    }

    override suspend fun save(investigation: Investigation) {
        willFailWith {
            if (saveErrors.isNotEmpty()) throw saveErrors.removeFirst()
            elements.saveOrUpdate(investigation, investigation.id)
        }
    }

    override suspend fun find(criteria: FindInvestigationCriteria): Investigation? =
        willFailWith {
            when (criteria) {
                is FindInvestigationCriteria.ById -> elements[criteria.id]
                is FindInvestigationCriteria.ByIdAndOwner -> elements[criteria.id]?.takeIf { it.userId == criteria.userId }
                is FindInvestigationCriteria.ActiveByUserAndCase ->
                    elements.values.firstOrNull {
                        it.userId == criteria.userId && it.caseId == criteria.caseId && it.isOngoing()
                    }
                is FindInvestigationCriteria.ActiveByDisplayCode ->
                    elements.values.firstOrNull { it.displayCode == criteria.displayCode && it.isOngoing() }
            }
        }

    override suspend fun exists(criteria: ExistsInvestigationCriteria): Boolean =
        willFailWith {
            when (criteria) {
                is ExistsInvestigationCriteria.ByDisplayCode -> elements.values.any { it.displayCode == criteria.displayCode }
            }
        }
}
