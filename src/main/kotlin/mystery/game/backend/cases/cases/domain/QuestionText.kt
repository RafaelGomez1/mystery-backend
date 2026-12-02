package mystery.game.backend.cases.cases.domain

@JvmInline
value class QuestionText private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): QuestionText = if (raw.isBlank()) throw onInvalid() else QuestionText(raw)
    }
}
