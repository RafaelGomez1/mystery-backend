package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother

object StageOutlineMother {
    fun random(
        id: StageId = StageIdMother.random(),
        hints: List<HintId> = listOf(HintIdMother.random(), HintIdMother.random()),
    ): StageOutline = StageOutline(id, hints)
}
