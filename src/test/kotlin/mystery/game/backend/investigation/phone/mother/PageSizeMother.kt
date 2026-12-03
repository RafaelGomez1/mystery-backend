package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.shared.mother.TestFaker

object PageSizeMother {
    fun random(): PageSize = of(TestFaker.faker.random.nextInt(1..PageSize.MAX))

    fun of(raw: Int): PageSize = PageSize.createOrElse(raw) { error("Invalid test page size: $raw") }
}
