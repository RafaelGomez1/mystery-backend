package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId

interface CaseRules {
    suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline?

    suspend fun stageContent(
        caseId: CaseId,
        userId: UserId,
        stage: StageId,
    ): StageContentOutline?

    suspend fun evidences(
        caseId: CaseId,
        userId: UserId,
        upTo: StageNumber,
    ): List<EvidenceOutline>?

    suspend fun phoneEvents(
        caseId: CaseId,
        userId: UserId,
        trigger: PhoneTrigger,
    ): List<PhoneEventOutline>?

    suspend fun characters(
        caseId: CaseId,
        userId: UserId,
    ): List<CharacterOutline>?

    suspend fun caseReference(
        caseId: CaseId,
        userId: UserId,
    ): CaseReference?

    suspend fun culprit(
        caseId: CaseId,
        userId: UserId,
    ): CharacterId?
}
