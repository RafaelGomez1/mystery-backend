package mystery.game.backend.investigation.investigation.infrastructure.rest.startintro

import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommand

class StartIntroApiMapper {
    fun toCommand(
        investigationId: String,
        ownerId: String,
    ): StartIntroCommand = StartIntroCommand(investigationId = investigationId, ownerId = ownerId)
}
