package mystery.game.backend.investigation.phone.infrastructure.database

import mystery.game.backend.investigation.phone.domain.CharacterId
import mystery.game.backend.investigation.phone.domain.CharacterName
import mystery.game.backend.investigation.phone.domain.MediaKey
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.MessageText
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.investigation.phone.domain.PhoneSender
import mystery.game.backend.investigation.phone.domain.SenderLabel
import mystery.game.backend.shared.id.InvestigationId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "phones")
data class JpaPhone(
    @Id val id: String,
    val entries: List<JpaPhoneEntry>,
)

data class JpaPhoneEntry(
    val kind: String,
    val phoneEventId: String,
    val number: Int,
    val receivedAt: Instant,
    val sender: JpaPhoneSender?,
    val content: JpaMessageContent?,
    val caller: JpaPhoneSender?,
    val recording: String?,
)

data class JpaPhoneSender(
    val kind: String,
    val characterId: String?,
    val name: String?,
    val label: String?,
)

data class JpaMessageContent(
    val kind: String,
    val text: String?,
    val key: String?,
)

private const val MESSAGE = "message"
private const val CALL = "call"
private const val KNOWN = "known"
private const val UNKNOWN = "unknown"
private const val TEXT = "text"
private const val IMAGE = "image"
private const val VOICE_NOTE = "voiceNote"

fun Phone.toDocument(): JpaPhone = JpaPhone(id = investigationId.value.toString(), entries = entries.map { it.toDocument() })

fun JpaPhone.toDomain(): Phone =
    Phone.restore(
        investigationId =
            InvestigationId.createOrElse(id) { IllegalStateException("Stored phone has an invalid id: $id") },
        entries = entries.map { it.toDomain(id) },
    )

private fun PhoneEntry.toDocument(): JpaPhoneEntry =
    when (val entry = content) {
        is PhoneEntryContent.Message ->
            JpaPhoneEntry(
                kind = MESSAGE,
                phoneEventId = phoneEventId.value,
                number = number.value,
                receivedAt = receivedAt.toInstant(),
                sender = entry.sender.toDocument(),
                content = entry.content.toDocument(),
                caller = null,
                recording = null,
            )
        is PhoneEntryContent.Call ->
            JpaPhoneEntry(
                kind = CALL,
                phoneEventId = phoneEventId.value,
                number = number.value,
                receivedAt = receivedAt.toInstant(),
                sender = null,
                content = null,
                caller = entry.caller.toDocument(),
                recording = entry.recording.value,
            )
    }

private fun PhoneSender.toDocument(): JpaPhoneSender =
    when (this) {
        is PhoneSender.Known -> JpaPhoneSender(KNOWN, character.value, name.value, null)
        is PhoneSender.Unknown -> JpaPhoneSender(UNKNOWN, null, null, label.value)
    }

private fun MessageContent.toDocument(): JpaMessageContent =
    when (this) {
        is MessageContent.Text -> JpaMessageContent(TEXT, text.value, null)
        is MessageContent.Image -> JpaMessageContent(IMAGE, null, key.value)
        is MessageContent.VoiceNote -> JpaMessageContent(VOICE_NOTE, null, key.value)
    }

private fun JpaPhoneEntry.toDomain(phoneId: String): PhoneEntry {
    fun corrupt(what: String) = IllegalStateException("Stored phone $phoneId has an entry with $what")

    val entryContent =
        when (kind) {
            MESSAGE ->
                PhoneEntryContent.Message(
                    (sender ?: throw corrupt("no sender")).toDomain(phoneId),
                    (content ?: throw corrupt("no content")).toDomain(phoneId),
                )
            CALL ->
                PhoneEntryContent.Call(
                    (caller ?: throw corrupt("no caller")).toDomain(phoneId),
                    MediaKey.createOrElse(recording ?: throw corrupt("no recording")) { corrupt("an invalid recording") },
                )
            else -> throw corrupt("an unknown kind: $kind")
        }
    return PhoneEntry.restore(
        phoneEventId = PhoneEventId.createOrElse(phoneEventId) { corrupt("an invalid phoneEventId") },
        number = PhoneEntryNumber.createOrElse(number) { corrupt("an invalid number: $number") },
        content = entryContent,
        receivedAt = receivedAt.atOffset(ZoneOffset.UTC),
    )
}

private fun JpaPhoneSender.toDomain(phoneId: String): PhoneSender {
    fun corrupt(what: String) = IllegalStateException("Stored phone $phoneId has a sender with $what")

    return when (kind) {
        KNOWN ->
            PhoneSender.Known(
                CharacterId.createOrElse(characterId ?: throw corrupt("no characterId")) { corrupt("an invalid characterId") },
                CharacterName.createOrElse(name ?: throw corrupt("no name")) { corrupt("an invalid name") },
            )
        UNKNOWN -> PhoneSender.Unknown(SenderLabel.createOrElse(label ?: throw corrupt("no label")) { corrupt("an invalid label") })
        else -> throw corrupt("an unknown kind: $kind")
    }
}

private fun JpaMessageContent.toDomain(phoneId: String): MessageContent {
    fun corrupt(what: String) = IllegalStateException("Stored phone $phoneId has a message content with $what")

    return when (kind) {
        TEXT -> MessageContent.Text(MessageText.createOrElse(text ?: throw corrupt("no text")) { corrupt("an invalid text") })
        IMAGE -> MessageContent.Image(MediaKey.createOrElse(key ?: throw corrupt("no key")) { corrupt("an invalid key") })
        VOICE_NOTE -> MessageContent.VoiceNote(MediaKey.createOrElse(key ?: throw corrupt("no key")) { corrupt("an invalid key") })
        else -> throw corrupt("an unknown kind: $kind")
    }
}
