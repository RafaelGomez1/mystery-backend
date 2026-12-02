package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.shared.id.StageId

object CaseOutlineMother {
    fun random(stages: List<StageOutline> = listOf(StageOutlineMother.random(), StageOutlineMother.random())): CaseOutline =
        CaseOutline.createOrElse(stages) { error("Invalid test case outline") }

    fun ofStageIds(ids: List<StageId>): CaseOutline = random(ids.map { StageOutlineMother.random(it) })
}
