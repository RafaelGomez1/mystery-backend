package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.EventDelay
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.shared.id.InvestigationId

data class EventToRecord(
    val investigationId: InvestigationId,
    val payload: InvestigationEventPayload,
    val delay: EventDelay = EventDelay.none(),
)
