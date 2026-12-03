package mystery.game.backend.investigation.phone.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.ImagePhoneContentPayload
import mystery.game.backend.infrastructure.contract.KnownPhoneSenderPayload
import mystery.game.backend.infrastructure.contract.PhoneCallEntryResponse
import mystery.game.backend.infrastructure.contract.PhoneEntriesResponse
import mystery.game.backend.infrastructure.contract.PhoneEntryResponse
import mystery.game.backend.infrastructure.contract.PhoneMessageContentPayload
import mystery.game.backend.infrastructure.contract.PhoneMessageEntryResponse
import mystery.game.backend.infrastructure.contract.PhoneSenderPayload
import mystery.game.backend.infrastructure.contract.TextPhoneContentPayload
import mystery.game.backend.infrastructure.contract.UnknownPhoneSenderPayload
import mystery.game.backend.infrastructure.contract.VoiceNotePhoneContentPayload
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQuery
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneSender

class SearchPhoneEntriesApiMapper {
    fun toQuery(
        investigationId: String,
        after: Int?,
        limit: Int?,
    ): SearchPhoneEntriesQuery = SearchPhoneEntriesQuery(investigationId, after ?: 0, limit ?: PageSize.MAX)

    fun toResponse(entries: List<PhoneEntry>): PhoneEntriesResponse = PhoneEntriesResponse(entries.map { it.toApi() })

    private fun PhoneEntry.toApi(): PhoneEntryResponse =
        when (val entry = content) {
            is PhoneEntryContent.Message ->
                PhoneMessageEntryResponse(
                    number = number.value,
                    phoneEventId = phoneEventId.value,
                    receivedAt = receivedAt,
                    sender = entry.sender.toApi(),
                    content = entry.content.toApi(),
                )
            is PhoneEntryContent.Call ->
                PhoneCallEntryResponse(
                    number = number.value,
                    phoneEventId = phoneEventId.value,
                    receivedAt = receivedAt,
                    caller = entry.caller.toApi(),
                    recording = entry.recording.value,
                )
        }

    private fun PhoneSender.toApi(): PhoneSenderPayload =
        when (this) {
            is PhoneSender.Known -> KnownPhoneSenderPayload(characterId = character.value, name = name.value)
            is PhoneSender.Unknown -> UnknownPhoneSenderPayload(label = label.value)
        }

    private fun MessageContent.toApi(): PhoneMessageContentPayload =
        when (this) {
            is MessageContent.Text -> TextPhoneContentPayload(text = text.value)
            is MessageContent.Image -> ImagePhoneContentPayload(key = key.value)
            is MessageContent.VoiceNote -> VoiceNotePhoneContentPayload(key = key.value)
        }
}
