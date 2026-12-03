package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.EventDelay
import mystery.game.backend.shared.id.InvestigationId

data class EventToRecord(
    val investigationId: InvestigationId,
    val payload: EventContent,
    val delay: EventDelay = EventDelay.none(),
)
