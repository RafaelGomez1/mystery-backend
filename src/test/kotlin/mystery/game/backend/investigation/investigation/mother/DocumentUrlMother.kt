package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.shared.mother.TestFaker

object DocumentUrlMother {
    fun random(): DocumentUrl = of("https://documents.test/${TestFaker.faker.random.nextInt(0..1_000_000)}.pdf")

    fun of(raw: String): DocumentUrl = DocumentUrl.createOrElse(raw) { error("Invalid test document url: $raw") }
}
