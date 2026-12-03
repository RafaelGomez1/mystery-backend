package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object StageOutlineMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.of(1),
        hints: List<HintId> = listOf(HintIdMother.random(), HintIdMother.random()),
    ): StageOutline = StageOutline(id, number, hints)
}
