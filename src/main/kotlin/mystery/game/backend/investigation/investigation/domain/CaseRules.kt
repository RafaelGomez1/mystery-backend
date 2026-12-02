package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

interface CaseRules {
    suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline?

    suspend fun phoneEvents(
        caseId: CaseId,
        userId: UserId,
        trigger: PhoneTrigger,
    ): List<PhoneEventOutline>?
}
