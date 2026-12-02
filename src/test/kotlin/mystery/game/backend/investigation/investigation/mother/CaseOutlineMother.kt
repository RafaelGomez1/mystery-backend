package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.StageIdMother

object CaseOutlineMother {
    fun random(stages: List<StageId> = listOf(StageIdMother.random(), StageIdMother.random())): CaseOutline = CaseOutline.createOrElse(stages) { error("Invalid test case outline") }
}
