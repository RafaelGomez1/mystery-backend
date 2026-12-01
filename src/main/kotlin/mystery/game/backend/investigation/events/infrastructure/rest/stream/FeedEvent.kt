package mystery.game.backend.investigation.events.infrastructure.rest.stream

import mystery.game.backend.investigation.events.domain.InvestigationEvent

sealed interface FeedEvent {
    val event: InvestigationEvent

    data class Replayed(override val event: InvestigationEvent) : FeedEvent

    data class Live(override val event: InvestigationEvent) : FeedEvent
}
