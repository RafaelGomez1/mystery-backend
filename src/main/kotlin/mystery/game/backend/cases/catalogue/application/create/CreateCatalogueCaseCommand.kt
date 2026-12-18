package mystery.game.backend.cases.catalogue.application.create

data class CreateCatalogueCaseCommand(
    val title: String,
    val price: PriceDefinition,
    val genre: String,
    val difficulty: String,
    val players: PlayersDefinition,
    val durationMinutes: Int,
    val synopsis: String,
    val intro: IntroDefinition,
    val stages: List<StageDefinition>,
    val characters: List<CharacterDefinition>,
    val phoneEvents: List<PhoneEventDefinition>,
)

data class IntroDefinition(
    val id: String,
    val title: String,
)

data class PriceDefinition(
    val amountMinor: Long,
    val currency: String,
)

data class PlayersDefinition(
    val min: Int,
    val max: Int,
)

data class StageDefinition(
    val id: String,
    val number: Int,
    val title: String,
    val challenge: ChallengeDefinition,
    val hints: List<HintDefinition>,
    val evidences: List<EvidenceDefinition>,
)

data class EvidenceDefinition(
    val id: String,
    val name: String,
)

data class HintDefinition(
    val id: String,
    val number: Int,
    val text: String,
)

sealed interface ChallengeDefinition {
    data class Question(val text: String, val solution: String, val walkthrough: String?) : ChallengeDefinition

    data class CulpritSelection(val culprit: String, val walkthrough: String) : ChallengeDefinition
}

data class CharacterDefinition(
    val id: String,
    val name: String,
)

data class PhoneEventDefinition(
    val id: String,
    val trigger: TriggerDefinition,
    val delaySeconds: Long,
    val action: PhoneActionDefinition,
)

sealed interface TriggerDefinition {
    data class StageUnlocked(val stage: String) : TriggerDefinition

    data class HintRevealed(val stage: String, val hint: String) : TriggerDefinition

    data class SolutionRevealed(val stage: String) : TriggerDefinition
}

sealed interface PhoneActionDefinition {
    data class Message(val sender: SenderDefinition, val content: MessageContentDefinition) : PhoneActionDefinition

    data class Call(val caller: SenderDefinition, val recording: String) : PhoneActionDefinition
}

sealed interface MessageContentDefinition {
    data class Text(val text: String) : MessageContentDefinition

    data class Image(val key: String) : MessageContentDefinition

    data class VoiceNote(val key: String) : MessageContentDefinition
}

sealed interface SenderDefinition {
    data class Known(val character: String) : SenderDefinition

    data class Unknown(val label: String) : SenderDefinition
}
