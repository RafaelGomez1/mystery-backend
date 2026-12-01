package mystery.game.backend.investigation.events.infrastructure.rest.stream

import jakarta.annotation.PreDestroy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import mystery.game.backend.infrastructure.api.StreamInvestigationEventsApi
import mystery.game.backend.infrastructure.contract.InvestigationEventStreamRole
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import org.springframework.web.bind.annotation.RestController

@RestController
class StreamInvestigationEventsController(
    searchHandler: SearchInvestigationEventsQueryHandler,
    latestHandler: FindLatestSequenceQueryHandler,
) : StreamInvestigationEventsApi {
    private val feed = InvestigationEventFeed(searchHandler, latestHandler)
    private val mapper = StreamInvestigationEventsApiMapper()
    private val heartbeat = SseHeartbeat()

    override fun streamInvestigationEvents(
        investigationId: String,
        role: InvestigationEventStreamRole,
        lastEventId: Long?,
        lastEventID: Long?,
    ): Flow<StreamedInvestigationEventSse> =
        flow {
            val events = feed.subscribe(investigationId, mapper.toRole(role), lastEventID ?: lastEventId)
            emitAll(merge(events.map(mapper::toSse), heartbeat.beats()))
        }

    @PreDestroy
    fun close() = feed.close()
}
