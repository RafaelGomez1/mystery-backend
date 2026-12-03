package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.EvidenceName
import mystery.game.backend.shared.mother.TestFaker

object EvidenceNameMother {
    fun random(): EvidenceName = of("evidence ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): EvidenceName = EvidenceName.createOrElse(raw) { error("Invalid test evidence name: $raw") }
}
