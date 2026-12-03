package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.CharacterName
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.MessageText
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SenderLabel

object EventContentCodec {
    private const val PHONE_EVENT = "phoneEventId"
    private const val SENDER = "sender"
    private const val CALLER = "caller"
    private const val CONTENT = "content"
    private const val RECORDING = "recording"
    private const val KIND = "kind"
    private const val CHARACTER_ID = "characterId"
    private const val NAME = "name"
    private const val LABEL = "label"
    private const val TEXT = "text"
    private const val KEY = "key"
    private const val KNOWN = "known"
    private const val UNKNOWN = "unknown"
    private const val IMAGE = "image"
    private const val VOICE_NOTE = "voiceNote"

    fun encode(content: EventContent): Pair<EventType, Map<String, Any>> =
        when (content) {
            is EventContent.Notice -> {
                check(content.payload !is PhoneMessageReceived && content.payload !is PhoneCallReceived) {
                    "A delayed notice cannot announce a phone entry"
                }
                InvestigationEventPayloadCodec.encode(content.payload)
            }
            is EventContent.PhoneMessage ->
                EventType.PhoneMessageReceived to
                    mapOf(
                        PHONE_EVENT to content.phoneEventId.value,
                        SENDER to encode(content.sender),
                        CONTENT to encode(content.content),
                    )
            is EventContent.PhoneCall ->
                EventType.PhoneCallReceived to
                    mapOf(
                        PHONE_EVENT to content.phoneEventId.value,
                        CALLER to encode(content.caller),
                        RECORDING to content.recording.value,
                    )
        }

    fun decode(
        type: EventType,
        fields: Map<*, *>,
    ): EventContent =
        when (type) {
            EventType.PhoneMessageReceived ->
                EventContent.PhoneMessage(phoneEventId(fields), sender(fields, SENDER), content(fields))
            EventType.PhoneCallReceived ->
                EventContent.PhoneCall(phoneEventId(fields), sender(fields, CALLER), mediaKey(fields, RECORDING))
            else -> EventContent.Notice(InvestigationEventPayloadCodec.decode(type, fields))
        }

    private fun encode(sender: PhoneSender): Map<String, Any> =
        when (sender) {
            is PhoneSender.Known ->
                mapOf(KIND to KNOWN, CHARACTER_ID to sender.character.value, NAME to sender.name.value)
            is PhoneSender.Unknown -> mapOf(KIND to UNKNOWN, LABEL to sender.label.value)
        }

    private fun encode(content: PhoneMessageContent): Map<String, Any> =
        when (content) {
            is PhoneMessageContent.Text -> mapOf(KIND to TEXT, TEXT to content.text.value)
            is PhoneMessageContent.Image -> mapOf(KIND to IMAGE, KEY to content.key.value)
            is PhoneMessageContent.VoiceNote -> mapOf(KIND to VOICE_NOTE, KEY to content.key.value)
        }

    private fun phoneEventId(fields: Map<*, *>): PhoneEventId =
        PhoneEventId.createOrElse(string(fields, PHONE_EVENT)) { invalid(PHONE_EVENT) }

    private fun mediaKey(
        fields: Map<*, *>,
        name: String,
    ): MediaKey = MediaKey.createOrElse(string(fields, name)) { invalid(name) }

    private fun sender(
        fields: Map<*, *>,
        name: String,
    ): PhoneSender {
        val nested = nested(fields, name)
        return when (val kind = string(nested, KIND)) {
            KNOWN ->
                PhoneSender.Known(
                    CharacterId.createOrElse(string(nested, CHARACTER_ID)) { invalid("$name.$CHARACTER_ID") },
                    CharacterName.createOrElse(string(nested, NAME)) { invalid("$name.$NAME") },
                )
            UNKNOWN -> PhoneSender.Unknown(SenderLabel.createOrElse(string(nested, LABEL)) { invalid("$name.$LABEL") })
            else -> throw IllegalStateException("Stored event payload has an unknown $name kind: $kind")
        }
    }

    private fun content(fields: Map<*, *>): PhoneMessageContent {
        val nested = nested(fields, CONTENT)
        return when (val kind = string(nested, KIND)) {
            TEXT -> PhoneMessageContent.Text(MessageText.createOrElse(string(nested, TEXT)) { invalid("$CONTENT.$TEXT") })
            IMAGE -> PhoneMessageContent.Image(mediaKey(nested, KEY))
            VOICE_NOTE -> PhoneMessageContent.VoiceNote(mediaKey(nested, KEY))
            else -> throw IllegalStateException("Stored event payload has an unknown $CONTENT kind: $kind")
        }
    }

    private fun nested(
        fields: Map<*, *>,
        name: String,
    ): Map<*, *> = fields[name] as? Map<*, *> ?: throw IllegalStateException("Stored event payload has no valid $name")

    private fun string(
        fields: Map<*, *>,
        name: String,
    ): String = fields[name] as? String ?: throw IllegalStateException("Stored event payload has no valid $name")

    private fun invalid(name: String): Throwable = IllegalStateException("Stored event payload has an invalid $name")
}
