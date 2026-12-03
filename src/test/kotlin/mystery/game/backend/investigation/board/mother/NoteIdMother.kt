package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.NoteId
import java.util.UUID

object NoteIdMother {
    fun random(): NoteId = of(UUID.randomUUID().toString())

    fun of(raw: String): NoteId = NoteId.createOrElse(raw) { error("Invalid test note id: $raw") }
}
