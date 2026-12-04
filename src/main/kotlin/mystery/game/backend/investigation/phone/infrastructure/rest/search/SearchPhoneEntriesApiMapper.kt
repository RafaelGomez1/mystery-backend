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
import mystery.game.backend.investigation.phone.application.search.PhoneEntriesPage
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQuery
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneSender
import mystery.game.backend.shared.security.ParticipantAuthentication

class SearchPhoneEntriesApiMapper {
    fun toQuery(
        participant: ParticipantAuthentication,
        after: Int?,
        limit: Int?,
    ): SearchPhoneEntriesQuery =
        SearchPhoneEntriesQuery(
            investigationId = participant.investigationId,
            caseId = participant.caseId,
            ownerId = participant.ownerId,
            afterEntry = after ?: 0,
            limit = limit ?: PageSize.MAX,
        )

    fun toResponse(page: PhoneEntriesPage): PhoneEntriesResponse =
        PhoneEntriesResponse(page.entries.map { entry -> entry.toApi(audioUrlOf = { page.audioUrls.getValue(entry.phoneEventId).value }) })

    private fun PhoneEntry.toApi(audioUrlOf: () -> String): PhoneEntryResponse =
        when (val entry = content) {
            is PhoneEntryContent.Message ->
                PhoneMessageEntryResponse(
                    number = number.value,
                    phoneEventId = phoneEventId.value,
                    receivedAt = receivedAt,
                    sender = entry.sender.toApi(),
                    content = entry.content.toApi(audioUrlOf),
                )
            is PhoneEntryContent.Call ->
                PhoneCallEntryResponse(
                    number = number.value,
                    phoneEventId = phoneEventId.value,
                    receivedAt = receivedAt,
                    caller = entry.caller.toApi(),
                    recording = entry.recording.value,
                    audioUrl = audioUrlOf(),
                )
        }

    private fun PhoneSender.toApi(): PhoneSenderPayload =
        when (this) {
            is PhoneSender.Known -> KnownPhoneSenderPayload(characterId = character.value, name = name.value)
            is PhoneSender.Unknown -> UnknownPhoneSenderPayload(label = label.value)
        }

    private fun MessageContent.toApi(audioUrlOf: () -> String): PhoneMessageContentPayload =
        when (this) {
            is MessageContent.Text -> TextPhoneContentPayload(text = text.value)
            is MessageContent.Image -> ImagePhoneContentPayload(key = key.value)
            is MessageContent.VoiceNote -> VoiceNotePhoneContentPayload(key = key.value, audioUrl = audioUrlOf())
        }
}
