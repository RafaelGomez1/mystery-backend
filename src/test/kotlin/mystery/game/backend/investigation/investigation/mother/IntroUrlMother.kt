package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.IntroUrl
import mystery.game.backend.shared.mother.TestFaker

object IntroUrlMother {
    fun random(): IntroUrl = of("https://documents.test/${TestFaker.faker.random.nextInt(0..1_000_000)}.mp4")

    fun of(raw: String): IntroUrl = IntroUrl.createOrElse(raw) { error("Invalid test intro url: $raw") }
}
