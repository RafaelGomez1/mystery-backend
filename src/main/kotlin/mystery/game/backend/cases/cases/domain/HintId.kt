package mystery.game.backend.cases.cases.domain

@JvmInline
value class HintId private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): HintId = if (raw.isBlank()) throw onInvalid() else HintId(raw)
    }
}
