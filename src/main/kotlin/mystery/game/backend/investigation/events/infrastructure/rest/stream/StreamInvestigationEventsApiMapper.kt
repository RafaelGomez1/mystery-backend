package mystery.game.backend.investigation.events.infrastructure.rest.stream

import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import mystery.game.backend.investigation.events.domain.ParticipantRole
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventResponseMapper
import mystery.game.backend.shared.security.ParticipantRole as SeatRole
import org.springframework.http.codec.ServerSentEvent

class StreamInvestigationEventsApiMapper {
    private val responses = InvestigationEventResponseMapper()

    fun toRole(role: SeatRole): ParticipantRole =
        when (role) {
            SeatRole.DISPLAY -> ParticipantRole.DISPLAY
            SeatRole.LEAD -> ParticipantRole.LEAD
            SeatRole.DETECTIVE -> ParticipantRole.DETECTIVE
        }

    fun toSse(
        feedEvent: FeedEvent,
        role: ParticipantRole,
    ): StreamedInvestigationEventSse {
        val response = responses.toResponse(feedEvent.event, role)
        val data =
            StreamedInvestigationEvent(
                investigationId = response.investigationId,
                sequence = response.sequence,
                type = response.type,
                audience = response.audience,
                createdAt = response.createdAt,
                payload = response.payload,
                replayed = feedEvent is FeedEvent.Replayed,
            )
        return ServerSentEvent.builder(data).id(response.sequence.toString()).event(response.type).build()
    }
}
