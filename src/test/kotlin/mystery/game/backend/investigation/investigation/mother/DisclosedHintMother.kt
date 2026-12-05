package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisclosedHint
import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.TestFaker

object DisclosedHintMother {
    fun random(
        number: HintNumber = HintNumberMother.of(1),
        id: HintId = HintIdMother.random(),
        text: HintText = HintTextMother.random(),
        revealed: Boolean = TestFaker.faker.random.nextBoolean(),
    ): DisclosedHint = DisclosedHint(number, id, text, revealed)
}
