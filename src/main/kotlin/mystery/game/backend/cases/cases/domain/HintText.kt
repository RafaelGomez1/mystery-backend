package mystery.game.backend.cases.cases.domain

@JvmInline
value class HintText private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): HintText = if (raw.isBlank()) throw onInvalid() else HintText(raw)
    }
}
