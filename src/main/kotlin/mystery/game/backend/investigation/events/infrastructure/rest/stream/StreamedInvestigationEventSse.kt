package mystery.game.backend.investigation.events.infrastructure.rest.stream

import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import org.springframework.http.codec.ServerSentEvent

typealias StreamedInvestigationEventSse = ServerSentEvent<StreamedInvestigationEvent>
