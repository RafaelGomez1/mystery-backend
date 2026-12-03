package mystery.game.backend.investigation.phone.infrastructure.database

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneRepository

class MongoPhoneRepository(
    private val repository: JpaPhoneRepository,
) : PhoneRepository {
    override suspend fun save(phone: Phone) {
        repository.save(phone.toDocument())
    }

    override suspend fun find(criteria: FindPhoneCriteria): Phone? =
        when (criteria) {
            is FindPhoneCriteria.ByInvestigation -> repository.findById(criteria.investigationId.value.toString())
        }?.toDomain()
}
