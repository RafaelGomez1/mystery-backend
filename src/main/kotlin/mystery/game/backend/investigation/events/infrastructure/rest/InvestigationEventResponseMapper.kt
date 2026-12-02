package mystery.game.backend.investigation.events.infrastructure.rest

import mystery.game.backend.infrastructure.contract.InvestigationEventAudience
import mystery.game.backend.infrastructure.contract.ImagePhoneContentPayload
import mystery.game.backend.infrastructure.contract.InvestigationEventResponse
import mystery.game.backend.infrastructure.contract.KnownPhoneSenderPayload
import mystery.game.backend.infrastructure.contract.PhoneMessageContentPayload
import mystery.game.backend.infrastructure.contract.PhoneSenderPayload
import mystery.game.backend.infrastructure.contract.TextPhoneContentPayload
import mystery.game.backend.infrastructure.contract.UnknownPhoneSenderPayload
import mystery.game.backend.infrastructure.contract.VoiceNotePhoneContentPayload
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.infrastructure.contract.InvestigationEventPayload as ApiPayload

class InvestigationEventResponseMapper {
    fun toResponse(event: InvestigationEvent): InvestigationEventResponse =
        InvestigationEventResponse(
            investigationId = event.investigationId.value,
            sequence = event.sequence.value,
            type = event.type().value,
            audience = event.audience().toApi(),
            createdAt = event.createdAt,
            payload = event.payload.toApi(),
        )

    private fun InvestigationEventPayload.toApi(): ApiPayload =
        when (this) {
            is InvestigationEnded -> ApiPayload()
            is StageUnlocked -> ApiPayload(stage = stage.value)
            is StageSolutionRevealed -> ApiPayload(stage = stage.value)
            is HintRevealed -> ApiPayload(stage = stage.value, hint = hint.value)
            is PhoneMessageReceived ->
                ApiPayload(phoneEventId = phoneEventId.value, sender = sender.toApi(), content = content.toApi())
            is PhoneCallReceived ->
                ApiPayload(phoneEventId = phoneEventId.value, caller = caller.toApi(), recording = recording.value)
        }

    private fun PhoneSender.toApi(): PhoneSenderPayload =
        when (this) {
            is PhoneSender.Known -> KnownPhoneSenderPayload(characterId = character.value, name = name.value)
            is PhoneSender.Unknown -> UnknownPhoneSenderPayload(label = label.value)
        }

    private fun PhoneMessageContent.toApi(): PhoneMessageContentPayload =
        when (this) {
            is PhoneMessageContent.Text -> TextPhoneContentPayload(text = text.value)
            is PhoneMessageContent.Image -> ImagePhoneContentPayload(key = key.value)
            is PhoneMessageContent.VoiceNote -> VoiceNotePhoneContentPayload(key = key.value)
        }

    private fun Audience.toApi(): InvestigationEventAudience =
        when (this) {
            is Audience.Everyone -> InvestigationEventAudience.EVERYONE
            is Audience.DisplayAndLead -> InvestigationEventAudience.DISPLAY_AND_LEAD
            is Audience.LeadOnly -> InvestigationEventAudience.LEAD_ONLY
        }
}
