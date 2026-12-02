package mystery.game.backend.shared.id

@JvmInline
value class StageId private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): StageId = if (raw.isBlank()) throw onInvalid() else StageId(raw)
    }
}
