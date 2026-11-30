package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.flow.toList
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.SearchInvestigationsCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation

class MongoInvestigationRepository(
    private val repository: JpaInvestigationRepository,
) : InvestigationRepository {
    override suspend fun save(investigation: Investigation) {
        repository.save(investigation.toDocument())
    }

    override suspend fun find(criteria: FindInvestigationCriteria): Investigation? =
        when (criteria) {
            is FindInvestigationCriteria.ById -> repository.findById(criteria.id.value.toString())
            is FindInvestigationCriteria.ByDisplayCode -> repository.findByDisplayCode(criteria.displayCode.value)
            is FindInvestigationCriteria.ActiveByUserAndCase ->
                repository.findByActiveKey(activeKeyOf(criteria.userId, criteria.caseId))
        }?.toDomain()

    override suspend fun search(criteria: SearchInvestigationsCriteria): List<Investigation> =
        when (criteria) {
            is SearchInvestigationsCriteria.ByCase -> repository.findAllByCaseId(criteria.caseId.value.toString())
            is SearchInvestigationsCriteria.ByUser -> repository.findAllByUserId(criteria.userId.value.toString())
        }.toList().map { it.toDomain() }
}
