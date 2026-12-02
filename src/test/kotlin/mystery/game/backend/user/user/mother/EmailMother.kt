package mystery.game.backend.user.user.mother

import mystery.game.backend.user.user.domain.Email
import mystery.game.backend.shared.mother.TestFaker

object EmailMother {
    fun random(): Email = of(TestFaker.faker.internet.email())

    fun of(raw: String): Email = Email.createOrElse(raw) { error("Invalid test email: $raw") }
}
