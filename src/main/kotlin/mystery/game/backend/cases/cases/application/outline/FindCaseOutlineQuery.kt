package mystery.game.backend.cases.cases.application.outline

sealed interface FindCaseOutlineQuery<R : CaseOutlineView> {
    val caseId: String
    val ownerId: String

    data class Stages(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.Stages>

    data class Intro(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.Intro>

    data class IntroVideo(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.IntroVideo>

    data class Culprit(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.Culprit>

    data class Reference(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.Reference>

    data class Characters(
        override val caseId: String,
        override val ownerId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.Characters>

    data class EvidencesUpToStage(
        override val caseId: String,
        override val ownerId: String,
        val stageNumber: Int,
    ) : FindCaseOutlineQuery<CaseOutlineView.Evidences>

    data class StageContent(
        override val caseId: String,
        override val ownerId: String,
        val stageId: String,
    ) : FindCaseOutlineQuery<CaseOutlineView.StageContent>

    data class PhoneDocuments(
        override val caseId: String,
        override val ownerId: String,
        val phoneEventIds: List<String>,
    ) : FindCaseOutlineQuery<CaseOutlineView.PhoneDocuments>

    data class TriggeredPhoneEvents(
        override val caseId: String,
        override val ownerId: String,
        val trigger: TriggerQuery,
    ) : FindCaseOutlineQuery<CaseOutlineView.PhoneEvents>
}

sealed interface TriggerQuery {
    data class StageUnlocked(val stage: String) : TriggerQuery

    data class HintRevealed(val stage: String, val hint: String) : TriggerQuery

    data class SolutionRevealed(val stage: String) : TriggerQuery
}
