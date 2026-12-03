package mystery.game.backend.investigation.investigation.application.searchevidences

import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.EvidenceUrls
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class EvidenceSearcher(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val evidenceUrls: EvidenceUrls,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): List<EvidenceView> {
        val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        val caseId = investigation.caseId
        val currentStage = investigation.progress.currentStage
        val outline = caseRules.outline(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
        val current = outline.stage(currentStage) ?: throw StageNotFound(caseId, currentStage)
        val evidences = caseRules.evidences(caseId, ownerId, current.number) ?: throw CaseNotOwned(caseId, ownerId)
        return evidences.map {
            EvidenceView(
                id = it.id.value.toString(),
                name = it.name.value,
                stageId = it.stage.value,
                stageNumber = it.number.value,
                documentUrl = evidenceUrls.urlOf(it.id).value,
            )
        }
    }
}
