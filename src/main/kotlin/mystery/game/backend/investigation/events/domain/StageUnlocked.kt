package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.StageId

data class StageUnlocked(
    val stage: StageId,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.StageUnlocked

    override fun audience(): Audience = Audience.Everyone
}
