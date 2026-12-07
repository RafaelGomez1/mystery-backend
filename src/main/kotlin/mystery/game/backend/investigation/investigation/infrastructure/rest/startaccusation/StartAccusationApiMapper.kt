package mystery.game.backend.investigation.investigation.infrastructure.rest.startaccusation

import mystery.game.backend.investigation.investigation.application.startaccusation.StartAccusationCommand

class StartAccusationApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
    ): StartAccusationCommand = StartAccusationCommand(investigationId = investigationId, userId = userId)
}
