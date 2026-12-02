package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class DelayedEvent private constructor(
    val id: DelayedEventId,
    val investigationId: InvestigationId,
    val ownerId: UserId,
    val payload: InvestigationEventPayload,
    val visibleAt: OffsetDateTime,
) {
    companion object {
        fun schedule(
            id: DelayedEventId,
            investigationId: InvestigationId,
            ownerId: UserId,
            payload: InvestigationEventPayload,
            delay: EventDelay,
            at: OffsetDateTime,
        ): DelayedEvent = DelayedEvent(id, investigationId, ownerId, payload, at.utc().plus(delay.value))

        fun restore(
            id: DelayedEventId,
            investigationId: InvestigationId,
            ownerId: UserId,
            payload: InvestigationEventPayload,
            visibleAt: OffsetDateTime,
        ): DelayedEvent = DelayedEvent(id, investigationId, ownerId, payload, visibleAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
