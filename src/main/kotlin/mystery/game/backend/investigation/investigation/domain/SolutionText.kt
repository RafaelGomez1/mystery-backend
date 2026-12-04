package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class SolutionText private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): SolutionText = if (raw.isBlank()) throw onInvalid() else SolutionText(raw)
    }
}
