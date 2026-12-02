package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class FakeCaseRules : CaseRules {
    private val outlines = mutableMapOf<Pair<CaseId, UserId>, CaseOutline>()

    fun ownedBy(
        userId: UserId,
        caseId: CaseId,
        outline: CaseOutline,
    ) {
        outlines[caseId to userId] = outline
    }

    fun resetFake() {
        outlines.clear()
    }

    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? = outlines[caseId to userId]
}
