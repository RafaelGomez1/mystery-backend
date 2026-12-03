package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.phone.application.receive.MessageContentToReceive
import mystery.game.backend.investigation.phone.application.receive.PhoneEntryToReceive
import mystery.game.backend.investigation.phone.application.receive.PhoneSenderToReceive
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommand
import mystery.game.backend.shared.id.InvestigationId

class PhoneEntryCommandMapper {
    fun toCommand(
        investigationId: InvestigationId,
        content: EventContent.PhoneMessage,
    ): ReceivePhoneEntryCommand =
        ReceivePhoneEntryCommand(
            investigationId.value.toString(),
            content.phoneEventId.value,
            PhoneEntryToReceive.Message(content.sender.toReceive(), content.content.toReceive()),
        )

    fun toCommand(
        investigationId: InvestigationId,
        content: EventContent.PhoneCall,
    ): ReceivePhoneEntryCommand =
        ReceivePhoneEntryCommand(
            investigationId.value.toString(),
            content.phoneEventId.value,
            PhoneEntryToReceive.Call(content.caller.toReceive(), content.recording.value),
        )

    private fun PhoneSender.toReceive(): PhoneSenderToReceive =
        when (this) {
            is PhoneSender.Known -> PhoneSenderToReceive.Known(character.value, name.value)
            is PhoneSender.Unknown -> PhoneSenderToReceive.Unknown(label.value)
        }

    private fun PhoneMessageContent.toReceive(): MessageContentToReceive =
        when (this) {
            is PhoneMessageContent.Text -> MessageContentToReceive.Text(text.value)
            is PhoneMessageContent.Image -> MessageContentToReceive.Image(key.value)
            is PhoneMessageContent.VoiceNote -> MessageContentToReceive.VoiceNote(key.value)
        }
}
