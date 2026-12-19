package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.shared.casecontent.Hint
import mystery.game.backend.shared.casecontent.MessageContent
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Sender
import mystery.game.backend.shared.concurrency.mapInParallel
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CaseOutlineFinder(
    private val repository: CaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        ownerId: UserId,
        toFind: OutlineToFind,
    ): CaseOutlineView? =
        repository.find(ByIdAndOwner(caseId, ownerId))?.let { case ->
            when (toFind) {
                is OutlineToFind.Stages -> stages(case)
                is OutlineToFind.Intro -> CaseOutlineView.Intro(case.intro.id.value, case.intro.title.value)
                is OutlineToFind.IntroVideo -> introVideo(case)
                is OutlineToFind.Culprit -> CaseOutlineView.Culprit(case.culprit().value)
                is OutlineToFind.Reference -> CaseOutlineView.Reference(case.caseReference.value)
                is OutlineToFind.Characters ->
                    CaseOutlineView.Characters(case.characters.map { CharacterOutlineView(it.id.value, it.name.value) })
                is OutlineToFind.PhoneDocuments -> phoneDocuments(case, toFind)
                is OutlineToFind.StageContent -> stageContent(case, toFind)
                is OutlineToFind.EvidencesUpTo -> evidences(case, toFind)
                is OutlineToFind.TriggeredPhoneEvents -> phoneEvents(case, toFind)
            }
        }

    private fun stages(case: Case): CaseOutlineView.Stages =
        CaseOutlineView.Stages(
            case.stages.map { StageOutlineView(it.id.value, it.number.value, it.hints.map { hint -> hint.view() }) },
        )

    private suspend fun introVideo(case: Case): CaseOutlineView.IntroVideo {
        val reference = DocumentReference.Intro(case.caseReference)
        return CaseOutlineView.IntroVideo(if (documentClient.exists(reference)) documentClient.urlOf(reference).value else null)
    }

    private fun Hint.view(): HintView = HintView(id.value.toString(), number.value, text.value)

    private suspend fun phoneDocuments(
        case: Case,
        toFind: OutlineToFind.PhoneDocuments,
    ): CaseOutlineView.PhoneDocuments =
        CaseOutlineView.PhoneDocuments(
            case.phoneEvents.map { it.id }.filter { it in toFind.ids }.mapInParallel {
                val url = documentClient.urlOf(DocumentReference.Phone(case.caseReference, it))
                PhoneDocumentView(it.value, url.value)
            },
        )

    private fun stageContent(
        case: Case,
        toFind: OutlineToFind.StageContent,
    ): CaseOutlineView.StageContent? =
        case.stages.firstOrNull { it.id == toFind.stage }?.let { stage ->
            CaseOutlineView.StageContent(
                id = stage.id.value,
                number = stage.number.value,
                title = stage.title.value,
                challenge =
                    when (val challenge = stage.challenge) {
                        is Challenge.Question -> ChallengeView.Question(challenge.text.value, challenge.solution.value, challenge.walkthrough?.value)
                        is Challenge.CulpritSelection -> ChallengeView.CulpritSelection(challenge.walkthrough.value)
                    },
            )
        }

    private suspend fun evidences(
        case: Case,
        toFind: OutlineToFind.EvidencesUpTo,
    ): CaseOutlineView.Evidences =
        CaseOutlineView.Evidences(
            case.evidencesUpTo(toFind.number).mapInParallel {
                val url = documentClient.urlOf(DocumentReference.Evidence(case.caseReference, it.evidence.id))
                EvidenceView(it.stage.value, it.number.value, it.evidence.id.value.toString(), it.evidence.name.value, url.value)
            },
        )

    private fun phoneEvents(
        case: Case,
        toFind: OutlineToFind.TriggeredPhoneEvents,
    ): CaseOutlineView.PhoneEvents {
        val names = case.characters.associate { it.id to it.name.value }

        fun sender(sender: Sender): SenderView =
            when (sender) {
                is Sender.Known ->
                    SenderView.Known(
                        sender.character.value,
                        checkNotNull(names[sender.character]) { "Character ${sender.character.value} is not part of case ${case.id.value}" },
                    )
                is Sender.Unknown -> SenderView.Unknown(sender.label.value)
            }

        fun content(content: MessageContent): MessageContentView =
            when (content) {
                is MessageContent.Text -> MessageContentView.Text(content.text.value)
                is MessageContent.Image -> MessageContentView.Image(content.key.value)
                is MessageContent.VoiceNote -> MessageContentView.VoiceNote(content.key.value)
            }

        fun view(event: PhoneEvent): PhoneEventView =
            PhoneEventView(
                id = event.id.value,
                delaySeconds = event.delay.value.seconds,
                action =
                    when (val action = event.action) {
                        is PhoneAction.Message -> PhoneActionView.Message(sender(action.sender), content(action.content))
                        is PhoneAction.Call -> PhoneActionView.Call(sender(action.caller), action.recording.value)
                    },
            )

        return CaseOutlineView.PhoneEvents(case.phoneEventsFor(toFind.trigger).map(::view))
    }
}
