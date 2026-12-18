package mystery.game.backend.investigation.investigation.application.findintro

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.IntroDocument
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class IntroFinder(
    private val repository: InvestigationRepository,
    private val introDocument: IntroDocument,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): IntroView {
        val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        if (!investigation.isReadableAt(clock.now())) throw InvestigationNotFound(id)
        return when (investigation.progress.intro) {
            is IntroPhase.NotStarted -> IntroView(IntroPhaseView.NOT_STARTED, null)
            is IntroPhase.Started ->
                IntroView(IntroPhaseView.STARTED, introDocument.urlOf(investigation.caseId, ownerId)?.value)
            is IntroPhase.Finished -> IntroView(IntroPhaseView.FINISHED, null)
        }
    }
}
