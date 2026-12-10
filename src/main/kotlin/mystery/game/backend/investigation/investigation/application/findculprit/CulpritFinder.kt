package mystery.game.backend.investigation.investigation.application.findculprit

import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.ChallengeOutline
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class CulpritFinder(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): CulpritReveal {
        val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        if (!investigation.isReadableAt(clock.now())) throw InvestigationNotFound(id)
        investigation.requireFinished()
        val caseId = investigation.caseId
        val stage = investigation.progress.currentStage
        val culpritId = caseRules.culprit(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
        val characters = caseRules.characters(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
        val culprit = characters.firstOrNull { it.id == culpritId } ?: throw CharacterNotFound(culpritId)
        val content = caseRules.stageContent(caseId, ownerId, stage) ?: throw StageNotFound(caseId, stage)
        val walkthrough =
            when (val challenge = content.challenge) {
                is ChallengeOutline.CulpritSelection -> challenge.walkthrough
                is ChallengeOutline.Question -> error("Final stage ${stage.value} of case ${caseId.value} is not a culprit selection")
            }
        return CulpritReveal(culprit, walkthrough)
    }
}
