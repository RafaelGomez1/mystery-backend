package mystery.game.backend.user.user.mother

import mystery.game.backend.user.user.domain.GivenName
import mystery.game.backend.shared.mother.TestFaker

object GivenNameMother {
    fun random(): GivenName = of(TestFaker.faker.name.firstName())

    fun of(raw: String): GivenName = GivenName.createOrElse(raw) { error("Invalid test given name: $raw") }
}
