package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother

object HintOutlineMother {
    fun random(
        number: HintNumber = HintNumberMother.of(1),
        id: HintId = HintIdMother.random(),
        text: HintText = HintTextMother.random(),
    ): HintOutline = HintOutline(number, id, text)

    fun consecutive(count: Int): List<HintOutline> = (1..count).map { random(number = HintNumberMother.of(it)) }
}
