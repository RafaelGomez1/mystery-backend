package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.mother.HintIdMother

object HintOutlineMother {
    fun random(
        id: HintId = HintIdMother.random(),
        text: HintText = HintTextMother.random(),
    ): HintOutline = HintOutline(id, text)
}
