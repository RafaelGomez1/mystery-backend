package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.shared.mother.TestFaker

object NoteTextMother {
    fun random(): NoteText = of("note ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): NoteText = NoteText.createOrElse(raw) { error("Invalid test note text: $raw") }
}
