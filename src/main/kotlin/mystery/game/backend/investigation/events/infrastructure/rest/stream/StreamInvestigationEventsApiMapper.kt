package mystery.game.backend.investigation.events.infrastructure.rest.stream

import mystery.game.backend.infrastructure.contract.InvestigationEventStreamRole
import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import mystery.game.backend.investigation.events.domain.ParticipantRole
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventResponseMapper
import org.springframework.http.codec.ServerSentEvent

class StreamInvestigationEventsApiMapper {
    private val responses = InvestigationEventResponseMapper()

    fun toRole(role: InvestigationEventStreamRole): ParticipantRole =
        when (role) {
            InvestigationEventStreamRole.DISPLAY -> ParticipantRole.DISPLAY
            InvestigationEventStreamRole.LEAD -> ParticipantRole.LEAD
            InvestigationEventStreamRole.DETECTIVE -> ParticipantRole.DETECTIVE
        }

    fun toSse(feedEvent: FeedEvent): StreamedInvestigationEventSse {
        val response = responses.toResponse(feedEvent.event)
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
