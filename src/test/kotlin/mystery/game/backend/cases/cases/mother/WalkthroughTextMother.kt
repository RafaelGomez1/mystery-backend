package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.WalkthroughText
import mystery.game.backend.shared.mother.TestFaker

object WalkthroughTextMother {
    fun random(): WalkthroughText = of("walkthrough ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): WalkthroughText = WalkthroughText.createOrElse(raw) { error("Invalid test walkthrough: $raw") }
}
