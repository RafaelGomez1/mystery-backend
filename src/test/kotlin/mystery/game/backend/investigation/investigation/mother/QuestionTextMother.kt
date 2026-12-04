package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.QuestionText
import mystery.game.backend.shared.mother.TestFaker

object QuestionTextMother {
    fun random(): QuestionText = of("question ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): QuestionText = QuestionText.createOrElse(raw) { error("Invalid test question: $raw") }
}
