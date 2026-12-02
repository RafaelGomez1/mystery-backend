package mystery.game.backend.cases.cases.mother

import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.cases.cases.domain.Hint
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.cases.cases.domain.HintText

object HintMother {
    fun random(
        id: HintId = HintIdMother.random(),
        text: HintText = HintTextMother.random(),
    ): Hint = Hint(id, text)
}
