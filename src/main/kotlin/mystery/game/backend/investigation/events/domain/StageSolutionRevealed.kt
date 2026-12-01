package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.StageId

data class StageSolutionRevealed(
    val stage: StageId,
    val progressVersion: ProgressVersion,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.StageSolutionRevealed

    override fun audience(): Audience = Audience.DisplayAndLead
}
