package mystery.game.backend.identity.user.mother

import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.shared.mother.TestFaker

object SurnameMother {
    fun random(): Surname = of(TestFaker.faker.name.lastName())

    fun of(raw: String): Surname = Surname.createOrElse(raw) { error("Invalid test surname: $raw") }
}
