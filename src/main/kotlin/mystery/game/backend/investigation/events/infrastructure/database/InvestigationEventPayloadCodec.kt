package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.CharacterName
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.MessageText
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SenderLabel
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

object InvestigationEventPayloadCodec {
    private const val STAGE = "stage"
    private const val HINT = "hint"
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

    private val decoders: Map<EventType, (Map<*, *>) -> InvestigationEventPayload> =
        mapOf(
            EventType.InvestigationEnded to { _ -> InvestigationEnded },
            EventType.StageUnlocked to { fields -> StageUnlocked(stage(fields)) },
            EventType.StageSolutionRevealed to { fields -> StageSolutionRevealed(stage(fields)) },
            EventType.HintRevealed to { fields -> HintRevealed(stage(fields), hint(fields)) },
            EventType.PhoneMessageReceived to { fields ->
                PhoneMessageReceived(phoneEventId(fields), sender(fields, SENDER), content(fields))
            },
            EventType.PhoneCallReceived to { fields ->
                PhoneCallReceived(phoneEventId(fields), sender(fields, CALLER), mediaKey(fields, RECORDING))
            },
        )

    fun encode(payload: InvestigationEventPayload): Pair<EventType, Map<String, Any>> =
        when (payload) {
            is InvestigationEnded -> payload.type() to emptyMap()
            is StageUnlocked -> payload.type() to mapOf(STAGE to payload.stage.value)
            is StageSolutionRevealed -> payload.type() to mapOf(STAGE to payload.stage.value)
            is HintRevealed ->
                payload.type() to mapOf(STAGE to payload.stage.value, HINT to payload.hint.value.toString())
            is PhoneMessageReceived ->
                payload.type() to
                    mapOf(
                        PHONE_EVENT to payload.phoneEventId.value,
                        SENDER to encode(payload.sender),
                        CONTENT to encode(payload.content),
                    )
            is PhoneCallReceived ->
                payload.type() to
                    mapOf(
                        PHONE_EVENT to payload.phoneEventId.value,
                        CALLER to encode(payload.caller),
                        RECORDING to payload.recording.value,
                    )
        }

    fun decode(
        type: EventType,
        fields: Map<*, *>,
    ): InvestigationEventPayload {
        val decoder = decoders[type] ?: throw IllegalStateException("Stored event has an unknown type: ${type.value}")
        return decoder(fields)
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

    private fun stage(fields: Map<*, *>): StageId {
        val raw = string(fields, STAGE)
        return StageId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $STAGE: $raw") }
    }

    private fun hint(fields: Map<*, *>): HintId {
        val raw = string(fields, HINT)
        return HintId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $HINT: $raw") }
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
