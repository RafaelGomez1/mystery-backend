package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.MessageText
import mystery.game.backend.shared.mother.TestFaker

object MessageTextMother {
    fun random(): MessageText = of("message ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): MessageText = MessageText.createOrElse(raw) { error("Invalid test message: $raw") }
}
