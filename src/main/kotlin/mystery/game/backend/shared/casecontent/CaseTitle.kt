package mystery.game.backend.shared.casecontent

@JvmInline
value class CaseTitle private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CaseTitle = if (raw.isBlank()) throw onInvalid() else CaseTitle(raw)
    }
}
