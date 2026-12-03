package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEntryNumber
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

object InvestigationEventPayloadCodec {
    private const val STAGE = "stage"
    private const val HINT = "hint"
    private const val PHONE_EVENT = "phoneEventId"
    private const val ENTRY_NUMBER = "entryNumber"

    private val decoders: Map<EventType, (Map<*, *>) -> InvestigationEventPayload> =
        mapOf(
            EventType.InvestigationEnded to { _ -> InvestigationEnded },
            EventType.StageUnlocked to { fields -> StageUnlocked(stage(fields)) },
            EventType.StageSolutionRevealed to { fields -> StageSolutionRevealed(stage(fields)) },
            EventType.HintRevealed to { fields -> HintRevealed(stage(fields), hint(fields)) },
            EventType.PhoneMessageReceived to { fields -> PhoneMessageReceived(phoneEventId(fields), entryNumber(fields)) },
            EventType.PhoneCallReceived to { fields -> PhoneCallReceived(phoneEventId(fields), entryNumber(fields)) },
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
                    mapOf(PHONE_EVENT to payload.phoneEventId.value, ENTRY_NUMBER to payload.entryNumber.value)
            is PhoneCallReceived ->
                payload.type() to
                    mapOf(PHONE_EVENT to payload.phoneEventId.value, ENTRY_NUMBER to payload.entryNumber.value)
        }

    fun decode(
        type: EventType,
        fields: Map<*, *>,
    ): InvestigationEventPayload {
        val decoder = decoders[type] ?: throw IllegalStateException("Stored event has an unknown type: ${type.value}")
        return decoder(fields)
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

    private fun entryNumber(fields: Map<*, *>): PhoneEntryNumber {
        val raw = (fields[ENTRY_NUMBER] as? Number)?.toInt() ?: throw IllegalStateException("Stored event payload has no valid $ENTRY_NUMBER")
        return PhoneEntryNumber.createOrElse(raw) { invalid(ENTRY_NUMBER) }
    }

    private fun string(
        fields: Map<*, *>,
        name: String,
    ): String = fields[name] as? String ?: throw IllegalStateException("Stored event payload has no valid $name")

    private fun invalid(name: String): Throwable = IllegalStateException("Stored event payload has an invalid $name")
}
