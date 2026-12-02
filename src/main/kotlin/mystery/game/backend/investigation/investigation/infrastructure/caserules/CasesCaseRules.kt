package mystery.game.backend.investigation.investigation.infrastructure.caserules

import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQuery
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.application.outline.StageOutlineView
import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId

class CasesCaseRules(
    private val findOutline: FindCaseOutlineQueryHandler,
) : CaseRules {
    override suspend fun outline(
        caseId: CaseId,
        userId: UserId,
    ): CaseOutline? =
        findOutline.handle(FindCaseOutlineQuery(caseId.value.toString(), userId.value.toString()))?.let { view ->
            CaseOutline.createOrElse(view.stages.map { it.toOutline() }) { CaseWithoutStages(caseId) }
        }

    private fun StageOutlineView.toOutline(): StageOutline =
        StageOutline(
            id = StageId.createOrElse(id) { InvalidStageId(id) },
            hints = hints.map { hint -> HintId.createOrElse(hint) { InvalidHintId(hint) } },
        )
}
