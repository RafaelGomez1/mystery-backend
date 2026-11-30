package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.flow.toList
import mystery.game.backend.investigation.investigation.domain.port.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.port.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.port.SearchInvestigationsCriteria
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
        }?.toDomain()

    override suspend fun search(criteria: SearchInvestigationsCriteria): List<Investigation> =
        when (criteria) {
            is SearchInvestigationsCriteria.ByCase -> repository.findAllByCaseId(criteria.caseId.value.toString())
            is SearchInvestigationsCriteria.ByUser -> repository.findAllByUserId(criteria.userId.value.toString())
        }.toList().map { it.toDomain() }
}
