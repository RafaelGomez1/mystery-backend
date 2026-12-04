package mystery.game.backend.investigation.phone.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

interface PhoneAudio {
    suspend fun urlsOf(
        caseId: CaseId,
        ownerId: UserId,
        phoneEventIds: List<PhoneEventId>,
    ): Map<PhoneEventId, AudioUrl>?
}
