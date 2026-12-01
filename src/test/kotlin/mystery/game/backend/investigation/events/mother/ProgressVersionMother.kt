package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.ProgressVersion
import mystery.game.backend.shared.mother.TestFaker

object ProgressVersionMother {
    fun random(): ProgressVersion = of(TestFaker.faker.random.nextLong(0L, 1_000_000L))

    fun of(raw: Long): ProgressVersion =
        ProgressVersion.createOrElse(raw) { error("Invalid test progress version: $raw") }
}
