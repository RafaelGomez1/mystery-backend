package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class FakeCaseRules : CaseRules {
    private val outlines = mutableMapOf<Pair<CaseId, UserId>, CaseOutline>()
    private val owned = mutableSetOf<Pair<CaseId, UserId>>()
    private val phoneEvents = mutableMapOf<Triple<CaseId, UserId, PhoneTrigger>, List<PhoneEventOutline>>()

    fun ownedBy(
        userId: UserId,
        caseId: CaseId,
        outline: CaseOutline,
    ) {
        outlines[caseId to userId] = outline
        owned += caseId to userId
    }

    fun withPhoneEvents(
        userId: UserId,
        caseId: CaseId,
        trigger: PhoneTrigger,
        events: List<PhoneEventOutline>,
    ) {
        owned += caseId to userId
        phoneEvents[Triple(caseId, userId, trigger)] = events
    }

    fun resetFake() {
        outlines.clear()
        owned.clear()
        phoneEvents.clear()
    }

    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? = outlines[caseId to userId]

    override suspend fun phoneEvents(
        caseId: CaseId,
        userId: UserId,
        trigger: PhoneTrigger,
    ): List<PhoneEventOutline>? =
        if (caseId to userId in owned) phoneEvents[Triple(caseId, userId, trigger)].orEmpty() else null
}
