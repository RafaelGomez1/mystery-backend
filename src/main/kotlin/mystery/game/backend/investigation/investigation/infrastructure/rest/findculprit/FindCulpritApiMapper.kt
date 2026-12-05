package mystery.game.backend.investigation.investigation.infrastructure.rest.findculprit

import mystery.game.backend.infrastructure.contract.CulpritCharacterResponse
import mystery.game.backend.infrastructure.contract.CulpritResponse
import mystery.game.backend.investigation.investigation.application.findculprit.CulpritReveal
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQuery
import mystery.game.backend.shared.security.ParticipantAuthentication

class FindCulpritApiMapper {
    fun toQuery(
        investigationId: String,
        participant: ParticipantAuthentication,
    ): FindCulpritQuery = FindCulpritQuery(investigationId = investigationId, ownerId = participant.ownerId)

    fun toResponse(reveal: CulpritReveal): CulpritResponse =
        CulpritResponse(
            culprit = CulpritCharacterResponse(id = reveal.culprit.id.value, name = reveal.culprit.name.value),
            walkthrough = reveal.walkthrough.value,
        )
}
