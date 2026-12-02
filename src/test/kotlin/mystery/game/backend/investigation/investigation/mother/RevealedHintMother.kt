package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother

object RevealedHintMother {
    fun random(
        stage: StageId = StageIdMother.random(),
        hint: HintId = HintIdMother.random(),
    ): RevealedHint = RevealedHint(stage, hint)
}
