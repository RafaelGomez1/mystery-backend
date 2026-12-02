package mystery.game.backend.cases.cases.domain

@JvmInline
value class StageTitle private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): StageTitle = if (raw.isBlank()) throw onInvalid() else StageTitle(raw)
    }
}
