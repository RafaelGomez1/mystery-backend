package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.DetectiveName
import mystery.game.backend.shared.mother.TestFaker

object DetectiveNameMother {
    fun random(): DetectiveName = of("${TestFaker.faker.name.firstName()} ${TestFaker.faker.random.nextInt(0..99_999)}")

    fun of(raw: String): DetectiveName = DetectiveName.createOrElse(raw) { error("Invalid test detective name: $raw") }
}
