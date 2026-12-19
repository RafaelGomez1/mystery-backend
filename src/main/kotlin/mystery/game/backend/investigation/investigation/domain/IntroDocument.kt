package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

interface IntroDocument {
    suspend fun urlOf(
        caseId: CaseId,
        ownerId: UserId,
    ): IntroUrl?
}
