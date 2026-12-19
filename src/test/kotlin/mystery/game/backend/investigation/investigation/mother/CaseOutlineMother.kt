package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CaseOutline
import mystery.game.backend.investigation.investigation.domain.IntroOutline
import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.StageNumberMother

object CaseOutlineMother {
    fun random(
        stages: List<StageOutline> =
            listOf(
                StageOutlineMother.random(number = StageNumberMother.of(1)),
                StageOutlineMother.random(number = StageNumberMother.of(2)),
            ),
        intro: IntroOutline = IntroOutlineMother.random(),
    ): CaseOutline = CaseOutline.createOrElse(intro, stages) { error("Invalid test case outline") }

    fun ofStageIds(ids: List<StageId>): CaseOutline =
        random(ids.mapIndexed { index, id -> StageOutlineMother.random(id, StageNumberMother.of(index + 1)) })
}
