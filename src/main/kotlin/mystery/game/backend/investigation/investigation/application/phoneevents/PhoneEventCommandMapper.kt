package mystery.game.backend.investigation.investigation.application.phoneevents

import mystery.game.backend.investigation.events.application.record.PhoneContentToRecord
import mystery.game.backend.investigation.events.application.record.PhoneSenderToRecord
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventCommand
import mystery.game.backend.investigation.events.application.record.RecordPhoneCallReceived
import mystery.game.backend.investigation.events.application.record.RecordPhoneMessageReceived
import mystery.game.backend.investigation.investigation.domain.PhoneActionOutline
import mystery.game.backend.investigation.investigation.domain.PhoneContentOutline
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneSenderOutline
import mystery.game.backend.shared.id.InvestigationId

class PhoneEventCommandMapper {
    fun toCommands(
        investigationId: InvestigationId,
        events: List<PhoneEventOutline>,
    ): List<RecordInvestigationEventCommand> = events.map { it.toCommand(investigationId.value.toString()) }

    private fun PhoneEventOutline.toCommand(investigationId: String): RecordInvestigationEventCommand =
        when (val action = action) {
            is PhoneActionOutline.Message ->
                RecordPhoneMessageReceived(
                    investigationId,
                    id.value,
                    delay.value.seconds,
                    action.sender.toRecord(),
                    action.content.toRecord(),
                )
            is PhoneActionOutline.Call ->
                RecordPhoneCallReceived(investigationId, id.value, delay.value.seconds, action.caller.toRecord(), action.recording.value)
        }

    private fun PhoneSenderOutline.toRecord(): PhoneSenderToRecord =
        when (this) {
            is PhoneSenderOutline.Known -> PhoneSenderToRecord.Known(character.value, name.value)
            is PhoneSenderOutline.Unknown -> PhoneSenderToRecord.Unknown(label.value)
        }

    private fun PhoneContentOutline.toRecord(): PhoneContentToRecord =
        when (this) {
            is PhoneContentOutline.Text -> PhoneContentToRecord.Text(text.value)
            is PhoneContentOutline.Image -> PhoneContentToRecord.Image(key.value)
            is PhoneContentOutline.VoiceNote -> PhoneContentToRecord.VoiceNote(key.value)
        }
}
