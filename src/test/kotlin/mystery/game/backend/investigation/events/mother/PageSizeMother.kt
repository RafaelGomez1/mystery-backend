package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.shared.mother.TestFaker

object PageSizeMother {
    fun random(): PageSize = of(TestFaker.faker.random.nextInt(1..PageSize.MAX))

    fun of(raw: Int): PageSize = PageSize.createOrElse(raw) { error("Invalid test page size: $raw") }
}
