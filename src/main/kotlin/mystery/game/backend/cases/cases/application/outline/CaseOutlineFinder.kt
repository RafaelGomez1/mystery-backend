package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CaseOutlineFinder(
    private val repository: CaseRepository,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        ownerId: UserId,
    ): CaseOutlineView? =
        repository.find(ByIdAndOwner(caseId, ownerId))?.let { case ->
            CaseOutlineView(case.stages.map { StageOutlineView(it.id.value, it.hints.map { hint -> hint.id.value.toString() }) })
        }
}
