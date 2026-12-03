package mystery.game.backend.investigation.phone.application.open

import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.shared.id.InvestigationId

class PhoneOpener(private val repository: PhoneRepository) {
    suspend operator fun invoke(investigationId: InvestigationId) {
        repository.save(Phone.open(investigationId))
    }
}
