package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class SenderLabel private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): SenderLabel = if (raw.isBlank()) throw onInvalid() else SenderLabel(raw)
    }
}
