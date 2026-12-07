package mystery.game.backend.investigation.investigation.application.find

import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class InvestigationFinder(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): InvestigationState {
        val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        if (!investigation.isReadableAt(clock.now())) throw InvestigationNotFound(id)
        val caseId = investigation.caseId
        val currentStage = investigation.progress.currentStage
        val outline = caseRules.outline(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
        val content = caseRules.stageContent(caseId, ownerId, currentStage) ?: throw StageNotFound(caseId, currentStage)
        return InvestigationState(
            id = investigation.id,
            caseId = caseId,
            status = investigation.status,
            startedAt = investigation.startedAt,
            hintsUsed = investigation.progress.hintsUsed,
            accusationAttemptsLeft = investigation.progress.failedAccusations.attemptsLeft(),
            accusation = investigation.progress.accusation,
            accusedCharacters = investigation.progress.accusedCharacters,
            stage = investigation.disclose(content, outline),
            totalStages = outline.stages.size,
        )
    }
}
