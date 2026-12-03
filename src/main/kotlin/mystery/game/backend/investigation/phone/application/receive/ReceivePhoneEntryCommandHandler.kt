package mystery.game.backend.investigation.phone.application.receive

import mystery.game.backend.investigation.phone.domain.CharacterId
import mystery.game.backend.investigation.phone.domain.CharacterName
import mystery.game.backend.investigation.phone.domain.MediaKey
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.MessageText
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.PhoneSender
import mystery.game.backend.investigation.phone.domain.SenderLabel
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId

class ReceivePhoneEntryCommandHandler(
    repository: PhoneRepository,
    clock: Clock,
) {
    private val receiver = PhoneEntryReceiver(repository, clock)

    suspend fun handle(command: ReceivePhoneEntryCommand): ReceivePhoneEntryResult {
        val investigationId =
            InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val phoneEventId = PhoneEventId.createOrElse(command.phoneEventId) { corrupt("phoneEventId") }
        return receiver(investigationId, phoneEventId, command.entry.toDomain())
    }

    private fun PhoneEntryToReceive.toDomain(): PhoneEntryContent =
        when (this) {
            is PhoneEntryToReceive.Message -> PhoneEntryContent.Message(sender.toDomain(), content.toDomain())
            is PhoneEntryToReceive.Call -> PhoneEntryContent.Call(caller.toDomain(), mediaKey(recording))
        }

    private fun PhoneSenderToReceive.toDomain(): PhoneSender =
        when (this) {
            is PhoneSenderToReceive.Known ->
                PhoneSender.Known(
                    CharacterId.createOrElse(characterId) { corrupt("sender.characterId") },
                    CharacterName.createOrElse(name) { corrupt("sender.name") },
                )
            is PhoneSenderToReceive.Unknown -> PhoneSender.Unknown(SenderLabel.createOrElse(label) { corrupt("sender.label") })
        }

    private fun MessageContentToReceive.toDomain(): MessageContent =
        when (this) {
            is MessageContentToReceive.Text -> MessageContent.Text(MessageText.createOrElse(text) { corrupt("content.text") })
            is MessageContentToReceive.Image -> MessageContent.Image(mediaKey(key))
            is MessageContentToReceive.VoiceNote -> MessageContent.VoiceNote(mediaKey(key))
        }

    private fun mediaKey(raw: String): MediaKey = MediaKey.createOrElse(raw) { corrupt("mediaKey") }

    private fun corrupt(field: String): Throwable = IllegalStateException("Phone entry to receive has an invalid $field")
}
