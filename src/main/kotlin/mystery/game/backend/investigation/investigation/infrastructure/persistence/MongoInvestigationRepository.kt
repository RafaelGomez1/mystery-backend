package mystery.game.backend.investigation.investigation.infrastructure.persistence

import mystery.game.backend.investigation.investigation.domain.ExistsInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository

class MongoInvestigationRepository(
    private val repository: JpaInvestigationRepository,
) : InvestigationRepository {
    override suspend fun save(investigation: Investigation) {
        repository.save(investigation.toDocument())
    }

    override suspend fun find(criteria: FindInvestigationCriteria): Investigation? =
        when (criteria) {
            is FindInvestigationCriteria.ActiveByUserAndCase ->
                repository.findByActiveKey(activeKeyOf(criteria.userId, criteria.caseId))
        }?.toDomain()

    override suspend fun exists(criteria: ExistsInvestigationCriteria): Boolean =
        when (criteria) {
            is ExistsInvestigationCriteria.ByDisplayCode -> repository.existsByDisplayCode(criteria.displayCode.value)
        }
}
