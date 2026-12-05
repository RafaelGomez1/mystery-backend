package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.StageHints
import mystery.game.backend.investigation.investigation.domain.StageOutline
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object StageOutlineMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.of(1),
        hints: StageHints = StageHintsMother.consecutive(2),
    ): StageOutline = StageOutline(id, number, hints)
}
