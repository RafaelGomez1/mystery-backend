package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.CharacterOutline
import mystery.game.backend.investigation.investigation.domain.EvidenceOutline
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.StageContentOutline
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.CaseReferenceMother

class FakeCaseRules : CaseRules {
    private val outlines = mutableMapOf<Pair<CaseId, UserId>, CaseOutline>()
    private val owned = mutableSetOf<Pair<CaseId, UserId>>()
    private val phoneEvents = mutableMapOf<Triple<CaseId, UserId, PhoneTrigger>, List<PhoneEventOutline>>()
    private val evidences = mutableMapOf<Pair<CaseId, UserId>, List<EvidenceOutline>>()
    private val characters = mutableMapOf<Pair<CaseId, UserId>, List<CharacterOutline>>()
    private val culprits = mutableMapOf<Pair<CaseId, UserId>, CharacterId>()
    private val references = mutableMapOf<Pair<CaseId, UserId>, CaseReference>()
    private val stageContents = mutableMapOf<Triple<CaseId, UserId, StageId>, StageContentOutline>()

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

    fun withCulprit(
        userId: UserId,
        caseId: CaseId,
        culprit: CharacterId,
    ) {
        owned += caseId to userId
        culprits[caseId to userId] = culprit
    }

    fun withCaseReference(
        userId: UserId,
        caseId: CaseId,
        reference: CaseReference,
    ) {
        owned += caseId to userId
        references[caseId to userId] = reference
    }

    fun withStageContent(
        userId: UserId,
        caseId: CaseId,
        content: StageContentOutline,
    ) {
        owned += caseId to userId
        stageContents[Triple(caseId, userId, content.id)] = content
    }

    fun resetFake() {
        outlines.clear()
        owned.clear()
        phoneEvents.clear()
        evidences.clear()
        characters.clear()
        culprits.clear()
        references.clear()
        stageContents.clear()
    }

    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? = outlines[caseId to userId]

    override suspend fun stageContent(
        caseId: CaseId,
        userId: UserId,
        stage: StageId,
    ): StageContentOutline? = if (caseId to userId in owned) stageContents[Triple(caseId, userId, stage)] else null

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

    override suspend fun caseReference(
        caseId: CaseId,
        userId: UserId,
    ): CaseReference? = if (caseId to userId in owned) references[caseId to userId] ?: DEFAULT_REFERENCE else null

    override suspend fun culprit(
        caseId: CaseId,
        userId: UserId,
    ): CharacterId? = if (caseId to userId in owned) culprits[caseId to userId] else null

    private companion object {
        val DEFAULT_REFERENCE = CaseReferenceMother.of("DEFAULT1")
    }
}
