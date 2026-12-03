package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CharacterOutline
import mystery.game.backend.investigation.investigation.domain.EvidenceOutline
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId

class FakeCaseRules : CaseRules {
    private val outlines = mutableMapOf<Pair<CaseId, UserId>, CaseOutline>()
    private val owned = mutableSetOf<Pair<CaseId, UserId>>()
    private val phoneEvents = mutableMapOf<Triple<CaseId, UserId, PhoneTrigger>, List<PhoneEventOutline>>()
    private val evidences = mutableMapOf<Pair<CaseId, UserId>, List<EvidenceOutline>>()
    private val characters = mutableMapOf<Pair<CaseId, UserId>, List<CharacterOutline>>()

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

    fun outlineWithoutOwnership(
        userId: UserId,
        caseId: CaseId,
        outline: CaseOutline,
    ) {
        outlines[caseId to userId] = outline
    }

    fun withEvidences(
        userId: UserId,
        caseId: CaseId,
        evidences: List<EvidenceOutline>,
    ) {
        owned += caseId to userId
        this.evidences[caseId to userId] = evidences
    }

    fun withCharacters(
        userId: UserId,
        caseId: CaseId,
        characters: List<CharacterOutline>,
    ) {
        owned += caseId to userId
        this.characters[caseId to userId] = characters
    }

    fun resetFake() {
        outlines.clear()
        owned.clear()
        phoneEvents.clear()
        evidences.clear()
        characters.clear()
    }

    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? = outlines[caseId to userId]

    override suspend fun evidences(
        caseId: CaseId,
        userId: UserId,
        upTo: StageNumber,
    ): List<EvidenceOutline>? =
        if (caseId to userId in owned) {
            evidences[caseId to userId].orEmpty().filter { it.number <= upTo }.sortedBy { it.number }
        } else {
            null
        }

    override suspend fun phoneEvents(
        caseId: CaseId,
        userId: UserId,
        trigger: PhoneTrigger,
    ): List<PhoneEventOutline>? =
        if (caseId to userId in owned) phoneEvents[Triple(caseId, userId, trigger)].orEmpty() else null

    override suspend fun characters(
        caseId: CaseId,
        userId: UserId,
    ): List<CharacterOutline>? = if (caseId to userId in owned) characters[caseId to userId].orEmpty() else null
}
