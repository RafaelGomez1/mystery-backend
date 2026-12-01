package mystery.game.backend.investigation.events.infrastructure.rest.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.infrastructure.api.SearchInvestigationEventsApi
import mystery.game.backend.infrastructure.contract.InvestigationEventResponse
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchInvestigationEventsController(
    private val handler: SearchInvestigationEventsQueryHandler,
) : SearchInvestigationEventsApi {
    private val mapper = SearchInvestigationEventsApiMapper()

    override fun searchInvestigationEvents(
        investigationId: String,
        afterSequence: Long?,
        limit: Int,
    ): Flow<InvestigationEventResponse> =
        flow {
            handler.handle(mapper.toQuery(investigationId, afterSequence ?: FIRST_EVENT, limit)).forEach { emit(mapper.toResponse(it)) }
        }

    // The OpenAPI generator emits an unparsable default ("0L") for an int64 parameter, so the default lives here.
    private companion object {
        const val FIRST_EVENT = 0L
    }
}
