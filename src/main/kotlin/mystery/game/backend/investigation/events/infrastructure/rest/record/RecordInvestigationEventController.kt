package mystery.game.backend.investigation.events.infrastructure.rest.record

import mystery.game.backend.infrastructure.api.RecordInvestigationEventApi
import mystery.game.backend.infrastructure.contract.RecordInvestigationEventRequest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RecordInvestigationEventController(
    private val handler: RecordInvestigationEventsCommandHandler,
) : RecordInvestigationEventApi {
    private val mapper = RecordInvestigationEventApiMapper()

    override suspend fun recordInvestigationEvent(
        investigationId: String,
        recordInvestigationEventRequest: RecordInvestigationEventRequest,
    ) {
        handler.handle(listOf(mapper.toCommand(investigationId, recordInvestigationEventRequest)), authenticatedUserId())
    }
}
