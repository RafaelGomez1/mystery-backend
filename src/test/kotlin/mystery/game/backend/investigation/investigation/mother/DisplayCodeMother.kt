package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.shared.mother.TestFaker

object DisplayCodeMother {
    fun random(): DisplayCode =
        of(String(CharArray(DisplayCode.LENGTH) { '0' + TestFaker.faker.random.nextInt(0..9) }))

    fun of(raw: String): DisplayCode = DisplayCode.createOrElse(raw) { error("Invalid test display code: $raw") }
}
