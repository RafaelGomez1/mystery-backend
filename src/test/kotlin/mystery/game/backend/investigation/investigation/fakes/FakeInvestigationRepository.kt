package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.SearchInvestigationsCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationId
import mystery.game.backend.shared.fakes.FakeRepository

class FakeInvestigationRepository :
    InvestigationRepository,
    FakeRepository<InvestigationId, Investigation> {
    override val elements = mutableMapOf<InvestigationId, Investigation>()
    override val errors = mutableListOf<Throwable>()

    override suspend fun save(investigation: Investigation) {
        willFailWith { elements.saveOrUpdate(investigation, investigation.id) }
    }

    override suspend fun find(criteria: FindInvestigationCriteria): Investigation? =
        willFailWith {
            when (criteria) {
                is FindInvestigationCriteria.ById -> elements[criteria.id]
                is FindInvestigationCriteria.ByDisplayCode -> elements.values.firstOrNull { it.displayCode == criteria.displayCode }
                is FindInvestigationCriteria.ActiveByUserAndCase ->
                    elements.values.firstOrNull {
                        it.userId == criteria.userId && it.caseId == criteria.caseId && it.isActive()
                    }
            }
        }

    override suspend fun search(criteria: SearchInvestigationsCriteria): List<Investigation> =
        willFailWith {
            when (criteria) {
                is SearchInvestigationsCriteria.ByCase -> elements.values.filter { it.caseId == criteria.caseId }
                is SearchInvestigationsCriteria.ByUser -> elements.values.filter { it.userId == criteria.userId }
            }
        }
}
