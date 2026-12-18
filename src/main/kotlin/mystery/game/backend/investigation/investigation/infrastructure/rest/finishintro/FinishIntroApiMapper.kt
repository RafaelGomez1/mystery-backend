package mystery.game.backend.investigation.investigation.infrastructure.rest.finishintro

import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommand
import mystery.game.backend.shared.security.ParticipantAuthentication

class FinishIntroApiMapper {
    fun toCommand(participant: ParticipantAuthentication): FinishIntroCommand =
        FinishIntroCommand(investigationId = participant.investigationId, ownerId = participant.ownerId)
}
