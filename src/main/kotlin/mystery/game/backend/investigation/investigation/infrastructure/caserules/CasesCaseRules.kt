package mystery.game.backend.investigation.investigation.infrastructure.caserules

import mystery.game.backend.cases.cases.application.outline.ChallengeView
import mystery.game.backend.cases.cases.application.outline.CaseOutlineView
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQuery
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.application.outline.EvidenceView
import mystery.game.backend.cases.cases.application.outline.HintView
import mystery.game.backend.cases.cases.application.outline.MessageContentView
import mystery.game.backend.cases.cases.application.outline.PhoneActionView
import mystery.game.backend.cases.cases.application.outline.PhoneEventView
import mystery.game.backend.cases.cases.application.outline.SenderView
import mystery.game.backend.cases.cases.application.outline.StageOutlineView
import mystery.game.backend.cases.cases.application.outline.TriggerQuery
import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.IntroOutline
import mystery.game.backend.investigation.investigation.domain.ChallengeOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.investigation.investigation.domain.CharacterOutline
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.CharacterName
import mystery.game.backend.investigation.investigation.domain.EvidenceId
import mystery.game.backend.investigation.investigation.domain.EvidenceName
import mystery.game.backend.investigation.investigation.domain.EvidenceOutline
import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.investigation.investigation.domain.MediaKey
import mystery.game.backend.investigation.investigation.domain.MessageText
import mystery.game.backend.investigation.investigation.domain.PhoneActionOutline
import mystery.game.backend.investigation.investigation.domain.PhoneContentOutline
import mystery.game.backend.investigation.investigation.domain.PhoneDelay
import mystery.game.backend.investigation.investigation.domain.PhoneEventId
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneSenderOutline
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.QuestionText
import mystery.game.backend.investigation.investigation.domain.SenderLabel
import mystery.game.backend.investigation.investigation.domain.SolutionText
import mystery.game.backend.investigation.investigation.domain.StageContentOutline
import mystery.game.backend.investigation.investigation.domain.StageHints
import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.investigation.investigation.domain.StageTitle
import mystery.game.backend.investigation.investigation.domain.WalkthroughText
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId

class CasesCaseRules(
    private val findOutline: FindCaseOutlineQueryHandler,
) : CaseRules {
    override suspend fun characters(
        caseId: CaseId,
        userId: UserId,
    ): List<CharacterOutline>? =
        findOutline.handle(FindCaseOutlineQuery.Characters(caseId.value.toString(), userId.value.toString()))?.characters?.map {
            CharacterOutline(
                CharacterId.createOrElse(it.id) { corrupt("characterId") },
                CharacterName.createOrElse(it.name) { corrupt("characterName") },
            )
        }

    override suspend fun caseReference(
        caseId: CaseId,
        userId: UserId,
    ): CaseReference? =
        findOutline.handle(FindCaseOutlineQuery.Reference(caseId.value.toString(), userId.value.toString()))?.let {
            CaseReference.createOrElse(it.caseReference) { corrupt("caseReference") }
        }

    override suspend fun culprit(
        caseId: CaseId,
        userId: UserId,
    ): CharacterId? =
        findOutline.handle(FindCaseOutlineQuery.Culprit(caseId.value.toString(), userId.value.toString()))?.let {
            CharacterId.createOrElse(it.characterId) { corrupt("culprit") }
        }

    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? =
        findOutline.handle(FindCaseOutlineQuery.Stages(caseId.value.toString(), userId.value.toString()))?.let { stages ->
            val intro = findOutline.handle(FindCaseOutlineQuery.Intro(caseId.value.toString(), userId.value.toString()))
            intro?.let { CaseOutline.createOrElse(it.toOutline(), stages.stages.map { stage -> stage.toOutline() }) { CaseWithoutStages(caseId) } }
        }

    override suspend fun stageContent(
        caseId: CaseId,
        userId: UserId,
        stage: StageId,
    ): StageContentOutline? =
        findOutline
            .handle(FindCaseOutlineQuery.StageContent(caseId.value.toString(), userId.value.toString(), stage.value))
            ?.toOutline()

    override suspend fun evidences(
        caseId: CaseId,
        userId: UserId,
        upTo: StageNumber,
    ): List<EvidenceOutline>? =
        findOutline
            .handle(FindCaseOutlineQuery.EvidencesUpToStage(caseId.value.toString(), userId.value.toString(), upTo.value))
            ?.evidences
            ?.map { it.toOutline() }

    override suspend fun phoneEvents(
        caseId: CaseId,
        userId: UserId,
        trigger: PhoneTrigger,
    ): List<PhoneEventOutline>? =
        findOutline
            .handle(FindCaseOutlineQuery.TriggeredPhoneEvents(caseId.value.toString(), userId.value.toString(), trigger.toQuery()))
            ?.events
            ?.map { it.toOutline() }

    private fun CaseOutlineView.Intro.toOutline(): IntroOutline =
        IntroOutline(
            StageId.createOrElse(id) { corrupt("intro id") },
            StageTitle.createOrElse(title) { corrupt("intro title") },
        )

    private fun StageOutlineView.toOutline(): StageOutline =
        StageOutline(
            id = StageId.createOrElse(id) { InvalidStageId(id) },
            number = StageNumber.createOrElse(number) { corrupt("stage number") },
            hints = StageHints.createOrElse(hints.map { it.toOutline() }) { corrupt("hints of stage $id") },
        )

    private fun CaseOutlineView.StageContent.toOutline(): StageContentOutline =
        StageContentOutline(
            id = StageId.createOrElse(id) { corrupt("stage id") },
            number = StageNumber.createOrElse(number) { corrupt("stage number") },
            title = StageTitle.createOrElse(title) { corrupt("stage title") },
            challenge =
                when (val view = challenge) {
                    is ChallengeView.Question ->
                        ChallengeOutline.Question(
                            QuestionText.createOrElse(view.text) { corrupt("question text") },
                            SolutionText.createOrElse(view.solution) { corrupt("solution text") },
                            view.walkthrough?.let { WalkthroughText.createOrElse(it) { corrupt("walkthrough text") } },
                        )
                    is ChallengeView.CulpritSelection ->
                        ChallengeOutline.CulpritSelection(WalkthroughText.createOrElse(view.walkthrough) { corrupt("walkthrough text") })
                },
        )

    private fun HintView.toOutline(): HintOutline =
        HintOutline(
            number = HintNumber.createOrElse(number) { corrupt("hint number") },
            id = HintId.createOrElse(id) { corrupt("hint id") },
            text = HintText.createOrElse(text) { corrupt("hint text") },
        )

    private fun EvidenceView.toOutline(): EvidenceOutline =
        EvidenceOutline(
            stage = StageId.createOrElse(stageId) { corrupt("evidence stage id") },
            number = StageNumber.createOrElse(stageNumber) { corrupt("evidence stage number") },
            id = EvidenceId.createOrElse(id) { corrupt("evidence id") },
            name = EvidenceName.createOrElse(name) { corrupt("evidence name") },
            documentUrl = DocumentUrl.createOrElse(documentUrl) { corrupt("evidence documentUrl") },
        )

    private fun PhoneTrigger.toQuery(): TriggerQuery =
        when (this) {
            is PhoneTrigger.StageUnlocked -> TriggerQuery.StageUnlocked(stage.value)
            is PhoneTrigger.HintRevealed -> TriggerQuery.HintRevealed(stage.value, hint.value.toString())
            is PhoneTrigger.SolutionRevealed -> TriggerQuery.SolutionRevealed(stage.value)
        }

    private fun PhoneEventView.toOutline(): PhoneEventOutline =
        PhoneEventOutline(
            id = PhoneEventId.createOrElse(id) { corrupt("id") },
            delay = PhoneDelay.createOrElse(delaySeconds) { corrupt("delaySeconds") },
            action =
                when (val view = action) {
                    is PhoneActionView.Message -> PhoneActionOutline.Message(view.sender.toOutline(), view.content.toOutline())
                    is PhoneActionView.Call -> PhoneActionOutline.Call(view.caller.toOutline(), mediaKey(view.recording))
                },
        )

    private fun SenderView.toOutline(): PhoneSenderOutline =
        when (this) {
            is SenderView.Known ->
                PhoneSenderOutline.Known(
                    CharacterId.createOrElse(characterId) { corrupt("sender.characterId") },
                    CharacterName.createOrElse(name) { corrupt("sender.name") },
                )
            is SenderView.Unknown -> PhoneSenderOutline.Unknown(SenderLabel.createOrElse(label) { corrupt("sender.label") })
        }

    private fun MessageContentView.toOutline(): PhoneContentOutline =
        when (this) {
            is MessageContentView.Text -> PhoneContentOutline.Text(MessageText.createOrElse(text) { corrupt("content.text") })
            is MessageContentView.Image -> PhoneContentOutline.Image(mediaKey(key))
            is MessageContentView.VoiceNote -> PhoneContentOutline.VoiceNote(mediaKey(key))
        }

    private fun mediaKey(raw: String): MediaKey = MediaKey.createOrElse(raw) { corrupt("mediaKey") }

    private fun corrupt(field: String): Throwable = IllegalStateException("The case has an invalid $field")
}
