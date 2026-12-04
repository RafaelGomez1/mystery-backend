package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.DocumentUrl
import mystery.game.backend.shared.mother.TestFaker

object DocumentUrlMother {
    fun random(): DocumentUrl = of("https://documents.test/${TestFaker.faker.random.nextInt(0..1_000_000)}.png")

    fun of(raw: String): DocumentUrl = DocumentUrl.createOrElse(raw) { error("Invalid test document url: $raw") }
}
