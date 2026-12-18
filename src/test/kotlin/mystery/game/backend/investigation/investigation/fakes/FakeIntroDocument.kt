package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.IntroDocument
import mystery.game.backend.investigation.investigation.domain.IntroUrl
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class FakeIntroDocument : IntroDocument {
    private val urls = mutableMapOf<Pair<CaseId, UserId>, IntroUrl>()

    fun storedFor(
        userId: UserId,
        caseId: CaseId,
        url: IntroUrl,
    ) {
        urls[caseId to userId] = url
    }

    fun resetFake() {
        urls.clear()
    }

    override suspend fun urlOf(
        caseId: CaseId,
        ownerId: UserId,
    ): IntroUrl? = urls[caseId to ownerId]
}
