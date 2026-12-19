package mystery.game.backend.investigation.investigation.infrastructure.rest.findintro

import mystery.game.backend.infrastructure.contract.IntroResponse
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQuery
import mystery.game.backend.investigation.investigation.application.findintro.IntroPhaseView
import mystery.game.backend.investigation.investigation.application.findintro.IntroView
import mystery.game.backend.shared.security.ParticipantAuthentication

class FindIntroApiMapper {
    fun toQuery(participant: ParticipantAuthentication): FindIntroQuery =
        FindIntroQuery(investigationId = participant.investigationId, ownerId = participant.ownerId)

    fun toResponse(view: IntroView): IntroResponse =
        IntroResponse(
            phase =
                when (view.phase) {
                    IntroPhaseView.NOT_STARTED -> IntroResponse.Phase.NOT_STARTED
                    IntroPhaseView.STARTED -> IntroResponse.Phase.STARTED
                    IntroPhaseView.FINISHED -> IntroResponse.Phase.FINISHED
                },
            url = view.url,
        )
}
