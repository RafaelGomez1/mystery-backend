package mystery.game.backend.investigation.events.infrastructure.rest.record

import mystery.game.backend.infrastructure.contract.RecordInvestigationEventRequest
import mystery.game.backend.infrastructure.contract.StageSolutionRevealedEventRequest
import mystery.game.backend.infrastructure.contract.StageUnlockedEventRequest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventCommand
import mystery.game.backend.investigation.events.application.record.RecordStageSolutionRevealed
import mystery.game.backend.investigation.events.application.record.RecordStageUnlocked

class RecordInvestigationEventApiMapper {
    fun toCommand(
        investigationId: String,
        request: RecordInvestigationEventRequest,
    ): RecordInvestigationEventCommand =
        when (request) {
            is StageUnlockedEventRequest ->
                RecordStageUnlocked(investigationId, request.stage, request.progressVersion)
            is StageSolutionRevealedEventRequest ->
                RecordStageSolutionRevealed(investigationId, request.stage, request.progressVersion)
        }
}
