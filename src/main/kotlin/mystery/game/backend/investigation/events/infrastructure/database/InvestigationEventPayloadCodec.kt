package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.ProgressVersion
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.StageId

object InvestigationEventPayloadCodec {
    private const val STAGE = "stage"
    private const val PROGRESS_VERSION = "progressVersion"

    private val decoders: Map<EventType, (Map<*, *>) -> InvestigationEventPayload> =
        mapOf(
            EventType.InvestigationEnded to { _ -> InvestigationEnded },
            EventType.StageUnlocked to { fields -> StageUnlocked(stage(fields), progressVersion(fields)) },
            EventType.StageSolutionRevealed to { fields ->
                StageSolutionRevealed(stage(fields), progressVersion(fields))
            },
        )

    fun encode(payload: InvestigationEventPayload): Pair<EventType, Map<String, Any>> =
        when (payload) {
            is InvestigationEnded -> payload.type() to emptyMap()
            is StageUnlocked ->
                payload.type() to mapOf(STAGE to payload.stage.value, PROGRESS_VERSION to payload.progressVersion.value)
            is StageSolutionRevealed ->
                payload.type() to mapOf(STAGE to payload.stage.value, PROGRESS_VERSION to payload.progressVersion.value)
        }

    fun decode(
        type: EventType,
        fields: Map<*, *>,
    ): InvestigationEventPayload {
        val decoder = decoders[type] ?: throw IllegalStateException("Stored event has an unknown type: ${type.value}")
        return decoder(fields)
    }

    private fun stage(fields: Map<*, *>): StageId {
        val raw = fields[STAGE] as? String ?: throw IllegalStateException("Stored event payload has no valid $STAGE")
        return StageId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $STAGE: $raw") }
    }

    private fun progressVersion(fields: Map<*, *>): ProgressVersion {
        val raw =
            (fields[PROGRESS_VERSION] as? Number)?.toLong()
                ?: throw IllegalStateException("Stored event payload has no valid $PROGRESS_VERSION")
        return ProgressVersion.createOrElse(raw) {
            IllegalStateException("Stored event payload has an invalid $PROGRESS_VERSION: $raw")
        }
    }
}
