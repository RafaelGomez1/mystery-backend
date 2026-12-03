package mystery.game.backend.investigation.phone.application.receive

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId

class PhoneEntryReceiver(
    private val repository: PhoneRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        phoneEventId: PhoneEventId,
        content: PhoneEntryContent,
    ): ReceivePhoneEntryResult {
        val phone =
            checkNotNull(repository.find(FindPhoneCriteria.ByInvestigation(investigationId))) {
                "Investigation ${investigationId.value} has no phone"
            }
        val updated = phone.receive(phoneEventId, content, clock.now())
        if (updated === phone) return ReceivePhoneEntryResult.AlreadyReceived
        repository.save(updated)
        return ReceivePhoneEntryResult.Received(updated.entries.last().number.value)
    }
}
