package mystery.game.backend.cases.catalogue.infrastructure.rest.create

import mystery.game.backend.infrastructure.contract.CallActionRequest
import mystery.game.backend.infrastructure.contract.CaseCharacterRequest
import mystery.game.backend.infrastructure.contract.CaseChallengeRequest
import mystery.game.backend.infrastructure.contract.CatalogueCaseCreatedResponse
import mystery.game.backend.infrastructure.contract.CaseMessageContentRequest
import mystery.game.backend.infrastructure.contract.CasePhoneActionRequest
import mystery.game.backend.infrastructure.contract.CasePhoneEventRequest
import mystery.game.backend.infrastructure.contract.CaseSenderRequest
import mystery.game.backend.infrastructure.contract.CaseStageRequest
import mystery.game.backend.infrastructure.contract.CaseTriggerRequest
import mystery.game.backend.infrastructure.contract.CreateCatalogueCaseRequest
import mystery.game.backend.infrastructure.contract.CulpritSelectionChallengeRequest
import mystery.game.backend.infrastructure.contract.HintRevealedTriggerRequest
import mystery.game.backend.infrastructure.contract.ImageContentRequest
import mystery.game.backend.infrastructure.contract.KnownSenderRequest
import mystery.game.backend.infrastructure.contract.MessageActionRequest
import mystery.game.backend.infrastructure.contract.QuestionChallengeRequest
import mystery.game.backend.infrastructure.contract.SolutionRevealedTriggerRequest
import mystery.game.backend.infrastructure.contract.StageUnlockedTriggerRequest
import mystery.game.backend.infrastructure.contract.TextContentRequest
import mystery.game.backend.infrastructure.contract.UnknownSenderRequest
import mystery.game.backend.infrastructure.contract.VoiceNoteContentRequest
import mystery.game.backend.cases.catalogue.application.create.CharacterDefinition
import mystery.game.backend.cases.catalogue.application.create.ChallengeDefinition
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommand
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseResult
import mystery.game.backend.cases.catalogue.application.create.IntroDefinition
import mystery.game.backend.cases.catalogue.application.create.PlayersDefinition
import mystery.game.backend.cases.catalogue.application.create.PriceDefinition
import mystery.game.backend.cases.catalogue.application.create.EvidenceDefinition
import mystery.game.backend.cases.catalogue.application.create.HintDefinition
import mystery.game.backend.cases.catalogue.application.create.MessageContentDefinition
import mystery.game.backend.cases.catalogue.application.create.PhoneActionDefinition
import mystery.game.backend.cases.catalogue.application.create.PhoneEventDefinition
import mystery.game.backend.cases.catalogue.application.create.SenderDefinition
import mystery.game.backend.cases.catalogue.application.create.StageDefinition
import mystery.game.backend.cases.catalogue.application.create.TriggerDefinition

class CreateCatalogueCaseApiMapper {
    fun toCommand(request: CreateCatalogueCaseRequest): CreateCatalogueCaseCommand =
        CreateCatalogueCaseCommand(
            title = request.title,
            price = PriceDefinition(request.price.amountMinor, request.price.currency),
            genre = request.genre,
            difficulty = request.difficulty,
            players = PlayersDefinition(request.players.min, request.players.max),
            durationMinutes = request.durationMinutes,
            synopsis = request.synopsis,
            intro = IntroDefinition(request.intro.id, request.intro.title),
            stages = request.stages.map { it.toDefinition() },
            characters = request.characters.map { it.toDefinition() },
            phoneEvents = request.phoneEvents.map { it.toDefinition() },
        )

    fun toResponse(result: CreateCatalogueCaseResult): CatalogueCaseCreatedResponse =
        CatalogueCaseCreatedResponse(id = result.id.value, caseReference = result.caseReference.value)

    private fun CaseStageRequest.toDefinition() =
        StageDefinition(
            id,
            number,
            title,
            challenge.toDefinition(),
            hints.map { HintDefinition(it.id, it.number, it.text) },
            evidences.orEmpty().map { EvidenceDefinition(it.id.toString(), it.name) },
        )

    private fun CaseChallengeRequest.toDefinition(): ChallengeDefinition =
        when (this) {
            is QuestionChallengeRequest -> ChallengeDefinition.Question(text, solution, walkthrough)
            is CulpritSelectionChallengeRequest -> ChallengeDefinition.CulpritSelection(culprit, walkthrough)
        }

    private fun CaseCharacterRequest.toDefinition() = CharacterDefinition(id, name)

    private fun CasePhoneEventRequest.toDefinition() =
        PhoneEventDefinition(id, trigger.toDefinition(), delaySeconds, action.toDefinition())

    private fun CaseTriggerRequest.toDefinition(): TriggerDefinition =
        when (this) {
            is StageUnlockedTriggerRequest -> TriggerDefinition.StageUnlocked(stage)
            is HintRevealedTriggerRequest -> TriggerDefinition.HintRevealed(stage, hint)
            is SolutionRevealedTriggerRequest -> TriggerDefinition.SolutionRevealed(stage)
        }

    private fun CasePhoneActionRequest.toDefinition(): PhoneActionDefinition =
        when (this) {
            is MessageActionRequest -> PhoneActionDefinition.Message(sender.toDefinition(), content.toDefinition())
            is CallActionRequest -> PhoneActionDefinition.Call(caller.toDefinition(), recording)
        }

    private fun CaseSenderRequest.toDefinition(): SenderDefinition =
        when (this) {
            is KnownSenderRequest -> SenderDefinition.Known(character)
            is UnknownSenderRequest -> SenderDefinition.Unknown(label)
        }

    private fun CaseMessageContentRequest.toDefinition(): MessageContentDefinition =
        when (this) {
            is TextContentRequest -> MessageContentDefinition.Text(text)
            is ImageContentRequest -> MessageContentDefinition.Image(key)
            is VoiceNoteContentRequest -> MessageContentDefinition.VoiceNote(key)
        }
}
