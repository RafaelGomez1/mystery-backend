package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.CharacterName
import mystery.game.backend.shared.casecontent.Delay
import mystery.game.backend.shared.casecontent.Evidence
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.casecontent.EvidenceName
import mystery.game.backend.shared.casecontent.Hint
import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.casecontent.HintText
import mystery.game.backend.shared.casecontent.MessageContent
import mystery.game.backend.shared.casecontent.MessageText
import mystery.game.backend.shared.casecontent.ObjectKey
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.casecontent.QuestionText
import mystery.game.backend.shared.casecontent.Sender
import mystery.game.backend.shared.casecontent.SenderLabel
import mystery.game.backend.shared.casecontent.SolutionText
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.StageTitle
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.casecontent.WalkthroughText
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCaseContent
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

class CaseParser {
    fun intro(raw: IntroDefinition): Intro =
        Intro(
            id = stageId(raw.id, "intro.id"),
            title = StageTitle.createOrElse(raw.title) { InvalidCaseContent("intro.title") },
        )

    fun stages(raw: List<StageDefinition>): List<Stage> = raw.mapIndexed { index, stage -> stage(stage, "stages[$index]") }

    fun characters(raw: List<CharacterDefinition>): List<Character> =
        raw.mapIndexed { index, character ->
            val path = "characters[$index]"
            Character(
                id = characterId(character.id, "$path.id"),
                name = CharacterName.createOrElse(character.name) { InvalidCaseContent("$path.name") },
            )
        }

    fun phoneEvents(raw: List<PhoneEventDefinition>): List<PhoneEvent> =
        raw.mapIndexed { index, event ->
            val path = "phoneEvents[$index]"
            PhoneEvent(
                id = PhoneEventId.createOrElse(event.id) { InvalidCaseContent("$path.id") },
                trigger = trigger(event.trigger, "$path.trigger"),
                delay = Delay.createOrElse(event.delaySeconds) { InvalidCaseContent("$path.delaySeconds") },
                action = action(event.action, "$path.action"),
            )
        }

    private fun stage(
        raw: StageDefinition,
        path: String,
    ): Stage =
        Stage(
            id = stageId(raw.id, "$path.id"),
            number = StageNumber.createOrElse(raw.number) { InvalidCaseContent("$path.number") },
            title = StageTitle.createOrElse(raw.title) { InvalidCaseContent("$path.title") },
            challenge = challenge(raw.challenge, "$path.challenge"),
            hints =
                raw.hints.mapIndexed { index, hint ->
                    Hint(
                        id = HintId.createOrElse(hint.id) { InvalidCaseContent("$path.hints[$index].id") },
                        number = HintNumber.createOrElse(hint.number) { InvalidCaseContent("$path.hints[$index].number") },
                        text = HintText.createOrElse(hint.text) { InvalidCaseContent("$path.hints[$index].text") },
                    )
                },
            evidences =
                raw.evidences.mapIndexed { index, evidence ->
                    Evidence(
                        id = EvidenceId.createOrElse(evidence.id) { InvalidCaseContent("$path.evidences[$index].id") },
                        name = EvidenceName.createOrElse(evidence.name) { InvalidCaseContent("$path.evidences[$index].name") },
                    )
                },
        )

    private fun challenge(
        raw: ChallengeDefinition,
        path: String,
    ): Challenge =
        when (raw) {
            is ChallengeDefinition.Question ->
                Challenge.Question(
                    QuestionText.createOrElse(raw.text) { InvalidCaseContent("$path.text") },
                    SolutionText.createOrElse(raw.solution) { InvalidCaseContent("$path.solution") },
                    raw.walkthrough?.let { walkthrough -> WalkthroughText.createOrElse(walkthrough) { InvalidCaseContent("$path.walkthrough") } },
                )
            is ChallengeDefinition.CulpritSelection ->
                Challenge.CulpritSelection(
                    characterId(raw.culprit, "$path.culprit"),
                    WalkthroughText.createOrElse(raw.walkthrough) { InvalidCaseContent("$path.walkthrough") },
                )
        }

    private fun trigger(
        raw: TriggerDefinition,
        path: String,
    ): Trigger =
        when (raw) {
            is TriggerDefinition.StageUnlocked -> Trigger.StageUnlocked(stageId(raw.stage, "$path.stage"))
            is TriggerDefinition.SolutionRevealed -> Trigger.SolutionRevealed(stageId(raw.stage, "$path.stage"))
            is TriggerDefinition.HintRevealed ->
                Trigger.HintRevealed(
                    stageId(raw.stage, "$path.stage"),
                    HintId.createOrElse(raw.hint) { InvalidCaseContent("$path.hint") },
                )
        }

    private fun action(
        raw: PhoneActionDefinition,
        path: String,
    ): PhoneAction =
        when (raw) {
            is PhoneActionDefinition.Message ->
                PhoneAction.Message(sender(raw.sender, "$path.sender"), content(raw.content, "$path.content"))
            is PhoneActionDefinition.Call ->
                PhoneAction.Call(sender(raw.caller, "$path.caller"), objectKey(raw.recording, "$path.recording"))
        }

    private fun content(
        raw: MessageContentDefinition,
        path: String,
    ): MessageContent =
        when (raw) {
            is MessageContentDefinition.Text ->
                MessageContent.Text(MessageText.createOrElse(raw.text) { InvalidCaseContent("$path.text") })
            is MessageContentDefinition.Image -> MessageContent.Image(objectKey(raw.key, "$path.key"))
            is MessageContentDefinition.VoiceNote -> MessageContent.VoiceNote(objectKey(raw.key, "$path.key"))
        }

    private fun sender(
        raw: SenderDefinition,
        path: String,
    ): Sender =
        when (raw) {
            is SenderDefinition.Known -> Sender.Known(characterId(raw.character, "$path.character"))
            is SenderDefinition.Unknown ->
                Sender.Unknown(SenderLabel.createOrElse(raw.label) { InvalidCaseContent("$path.label") })
        }

    private fun stageId(
        raw: String,
        path: String,
    ): StageId = StageId.createOrElse(raw) { InvalidCaseContent(path) }

    private fun characterId(
        raw: String,
        path: String,
    ): CharacterId = CharacterId.createOrElse(raw) { InvalidCaseContent(path) }

    private fun objectKey(
        raw: String,
        path: String,
    ): ObjectKey = ObjectKey.createOrElse(raw) { InvalidCaseContent(path) }
}
