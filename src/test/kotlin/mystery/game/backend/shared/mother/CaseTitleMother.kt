package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.mother.TestFaker

object CaseTitleMother {
    fun random(): CaseTitle = of("case title ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): CaseTitle = CaseTitle.createOrElse(raw) { error("Invalid test case title: $raw") }
}
