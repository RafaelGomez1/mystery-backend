package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.StageHints

object StageHintsMother {
    fun random(hints: List<HintOutline> = HintOutlineMother.consecutive(2)): StageHints = of(hints)

    fun of(hints: List<HintOutline>): StageHints = StageHints.createOrElse(hints) { error("Invalid test stage hints") }

    fun consecutive(count: Int): StageHints = of(HintOutlineMother.consecutive(count))

    fun none(): StageHints = of(emptyList())
}
