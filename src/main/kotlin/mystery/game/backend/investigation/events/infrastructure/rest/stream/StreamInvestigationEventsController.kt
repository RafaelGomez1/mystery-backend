package mystery.game.backend.investigation.events.infrastructure.rest.stream

import jakarta.annotation.PreDestroy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import mystery.game.backend.infrastructure.api.StreamInvestigationEventsApi
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class StreamInvestigationEventsController(
    searchHandler: SearchInvestigationEventsQueryHandler,
    latestHandler: FindLatestSequenceQueryHandler,
    promoteHandler: PromoteDueDelayedEventsCommandHandler,
    seatsHandler: SearchSeatsQueryHandler,
) : StreamInvestigationEventsApi {
    private val feed = InvestigationEventFeed(searchHandler, latestHandler, promoteHandler, seatsHandler)
    private val mapper = StreamInvestigationEventsApiMapper()
    private val heartbeat = SseHeartbeat()

    override fun streamInvestigationEvents(
        investigationId: String,
        seat: String,
        lastEventId: Long?,
        lastEventID: Long?,
    ): Flow<StreamedInvestigationEventSse> =
        flow {
            val participant = authenticatedParticipant()
            check(participant.investigationId == canonicalUuid(investigationId)) {
                "The authenticated seat belongs to another investigation than the requested one"
            }
            val role = mapper.toRole(participant.role)
            val events = feed.subscribe(participant.investigationId, participant.memberId, role, lastEventID ?: lastEventId).map { mapper.toSse(it, role) }
            emitAll(heartbeat.around(events))
        }

    @PreDestroy
    fun close() = feed.close()
}
