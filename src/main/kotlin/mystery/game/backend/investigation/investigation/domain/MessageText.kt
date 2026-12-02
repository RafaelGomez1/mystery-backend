package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class MessageText private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): MessageText = if (raw.isBlank()) throw onInvalid() else MessageText(raw)
    }
}
