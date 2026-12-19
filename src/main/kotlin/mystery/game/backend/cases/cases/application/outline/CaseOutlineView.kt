package mystery.game.backend.cases.cases.application.outline

sealed interface CaseOutlineView {
    data class Stages(val stages: List<StageOutlineView>) : CaseOutlineView

    data class PhoneEvents(val events: List<PhoneEventView>) : CaseOutlineView

    data class Evidences(val evidences: List<EvidenceView>) : CaseOutlineView

    data class Intro(val id: String, val title: String) : CaseOutlineView

    data class IntroVideo(val url: String?) : CaseOutlineView

    data class Culprit(val characterId: String) : CaseOutlineView

    data class Reference(val caseReference: String) : CaseOutlineView

    data class Characters(val characters: List<CharacterOutlineView>) : CaseOutlineView

    data class PhoneDocuments(val documents: List<PhoneDocumentView>) : CaseOutlineView

    data class StageContent(
        val id: String,
        val number: Int,
        val title: String,
        val challenge: ChallengeView,
    ) : CaseOutlineView
}

data class PhoneDocumentView(
    val phoneEventId: String,
    val url: String,
)

sealed interface ChallengeView {
    data class Question(val text: String, val solution: String, val walkthrough: String?) : ChallengeView

    data class CulpritSelection(val walkthrough: String) : ChallengeView
}

data class HintView(
    val id: String,
    val number: Int,
    val text: String,
)

data class CharacterOutlineView(
    val id: String,
    val name: String,
)

data class EvidenceView(
    val stageId: String,
    val stageNumber: Int,
    val id: String,
    val name: String,
    val documentUrl: String,
)

data class StageOutlineView(
    val id: String,
    val number: Int,
    val hints: List<HintView>,
)

data class PhoneEventView(
    val id: String,
    val delaySeconds: Long,
    val action: PhoneActionView,
)

sealed interface PhoneActionView {
    data class Message(val sender: SenderView, val content: MessageContentView) : PhoneActionView

    data class Call(val caller: SenderView, val recording: String) : PhoneActionView
}

sealed interface SenderView {
    data class Known(val characterId: String, val name: String) : SenderView

    data class Unknown(val label: String) : SenderView
}

sealed interface MessageContentView {
    data class Text(val text: String) : MessageContentView

    data class Image(val key: String) : MessageContentView

    data class VoiceNote(val key: String) : MessageContentView
}
