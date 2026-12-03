package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.StageId

data class StageSolutionRevealed(
    val stage: StageId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.StageSolutionRevealed

    override fun audience(): Audience = Audience.DisplayAndLead
}
