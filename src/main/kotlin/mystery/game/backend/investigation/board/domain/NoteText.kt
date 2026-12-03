package mystery.game.backend.investigation.board.domain

@JvmInline
value class NoteText private constructor(val value: String) {
    companion object {
        const val MAX_LENGTH = 500

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): NoteText = if (raw.isBlank() || raw.length > MAX_LENGTH) throw onInvalid() else NoteText(raw)
    }
}
