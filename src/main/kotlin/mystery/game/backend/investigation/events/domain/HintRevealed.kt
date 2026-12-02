package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

data class HintRevealed(
    val stage: StageId,
    val hint: HintId,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.HintRevealed

    override fun audience(): Audience = Audience.DisplayAndLead
}
