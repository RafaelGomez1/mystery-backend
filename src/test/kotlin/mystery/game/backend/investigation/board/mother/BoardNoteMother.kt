package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.BoardNote
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.shared.mother.ClockMother
import java.time.OffsetDateTime

object BoardNoteMother {
    fun random(
        id: NoteId = NoteIdMother.random(),
        content: NoteContent = NoteContentMother.random(),
        writtenAt: OffsetDateTime = ClockMother.now(),
    ): BoardNote = BoardNote.restore(id, content, writtenAt)
}
