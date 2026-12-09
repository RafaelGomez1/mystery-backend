package mystery.game.backend.cases.cases.infrastructure.rest.create

import mystery.game.backend.infrastructure.contract.CallActionRequest
import mystery.game.backend.infrastructure.contract.CaseCharacterRequest
import mystery.game.backend.infrastructure.contract.CaseChallengeRequest
import mystery.game.backend.infrastructure.contract.CaseCreatedResponse
import mystery.game.backend.infrastructure.contract.CaseMessageContentRequest
import mystery.game.backend.infrastructure.contract.CasePhoneActionRequest
import mystery.game.backend.infrastructure.contract.CasePhoneEventRequest
import mystery.game.backend.infrastructure.contract.CaseSenderRequest
import mystery.game.backend.infrastructure.contract.CaseStageRequest
import mystery.game.backend.infrastructure.contract.CaseTriggerRequest
import mystery.game.backend.infrastructure.contract.CreateCaseRequest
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
import mystery.game.backend.cases.cases.application.create.CharacterDefinition
import mystery.game.backend.cases.cases.application.create.ChallengeDefinition
import mystery.game.backend.cases.cases.application.create.CreateCaseCommand
import mystery.game.backend.cases.cases.application.create.CreateCaseResult
import mystery.game.backend.cases.cases.application.create.EvidenceDefinition
import mystery.game.backend.cases.cases.application.create.HintDefinition
import mystery.game.backend.cases.cases.application.create.MessageContentDefinition
import mystery.game.backend.cases.cases.application.create.PhoneActionDefinition
import mystery.game.backend.cases.cases.application.create.PhoneEventDefinition
import mystery.game.backend.cases.cases.application.create.SenderDefinition
import mystery.game.backend.cases.cases.application.create.StageDefinition
import mystery.game.backend.cases.cases.application.create.TriggerDefinition

class CreateCaseApiMapper {
    fun toCommand(request: CreateCaseRequest): CreateCaseCommand =
        CreateCaseCommand(
            ownerId = request.ownerId,
            purchaseId = request.purchaseId,
            caseReference = request.caseReference,
            purchasedAt = request.purchasedAt.toString(),
            title = request.title,
            stages = request.stages.map { it.toDefinition() },
            characters = request.characters.map { it.toDefinition() },
            phoneEvents = request.phoneEvents.map { it.toDefinition() },
        )

    fun toResponse(result: CreateCaseResult): CaseCreatedResponse = CaseCreatedResponse(id = result.id.value)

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
