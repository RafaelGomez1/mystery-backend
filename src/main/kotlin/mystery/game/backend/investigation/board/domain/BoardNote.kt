package mystery.game.backend.investigation.board.domain

import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class BoardNote private constructor(
    val id: NoteId,
    val content: NoteContent,
    val writtenAt: OffsetDateTime,
) {
    fun withText(text: NoteText): BoardNote = if (content.text == text) this else copy(content = content.withText(text))

    companion object {
        fun write(
            id: NoteId,
            content: NoteContent,
            at: OffsetDateTime,
        ): BoardNote = BoardNote(id, content, at.utc())

        fun restore(
            id: NoteId,
            content: NoteContent,
            writtenAt: OffsetDateTime,
        ): BoardNote = BoardNote(id, content, writtenAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
