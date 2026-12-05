package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Hint
import mystery.game.backend.cases.cases.domain.HintText
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother

object HintMother {
    fun random(
        id: HintId = HintIdMother.random(),
        number: HintNumber = HintNumberMother.of(1),
        text: HintText = HintTextMother.random(),
    ): Hint = Hint(id, number, text)

    fun consecutive(count: Int): List<Hint> = (1..count).map { random(number = HintNumberMother.of(it)) }
}
