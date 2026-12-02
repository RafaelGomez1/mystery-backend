package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class InvestigationEvent private constructor(
    val investigationId: InvestigationId,
    val sequence: SequenceNumber,
    val payload: InvestigationEventPayload,
    val createdAt: OffsetDateTime,
) {
    fun type(): EventType = payload.type()

    fun audience(): Audience = payload.audience()

    fun isTerminal(): Boolean = payload.isTerminal()

    fun isVisibleTo(role: ParticipantRole): Boolean = role in audience().roles()

    companion object {
        fun record(
            investigationId: InvestigationId,
            sequence: SequenceNumber,
            payload: InvestigationEventPayload,
            at: OffsetDateTime,
        ): InvestigationEvent = InvestigationEvent(investigationId, sequence, payload, at.utc())

        fun restore(
            investigationId: InvestigationId,
            sequence: SequenceNumber,
            payload: InvestigationEventPayload,
            createdAt: OffsetDateTime,
        ): InvestigationEvent = InvestigationEvent(investigationId, sequence, payload, createdAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
