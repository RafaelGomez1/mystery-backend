package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.shared.id.InvestigationId

class SavesThenFailsPhoneRepository(
    private val delegate: PhoneRepository,
) : PhoneRepository {
    var attemptedFor: InvestigationId? = null
        private set

    override suspend fun save(phone: Phone) {
        attemptedFor = phone.investigationId
        delegate.save(phone)
        throw IllegalStateException("The phone was written and then the write failed")
    }

    override suspend fun find(criteria: FindPhoneCriteria): Phone? = delegate.find(criteria)
}
