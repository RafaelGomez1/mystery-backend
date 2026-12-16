package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.StageId

data class StageSolutionRevealed(
    val stage: StageId,
    val position: StagePosition,
) : InvestigationNotice {
    override fun type(): EventType = EventType.StageSolutionRevealed

    override fun audience(): Audience =
        when (position) {
            is StagePosition.Intermediate -> Audience.Everyone
            is StagePosition.Last -> Audience.DisplayAndLead
        }
}
