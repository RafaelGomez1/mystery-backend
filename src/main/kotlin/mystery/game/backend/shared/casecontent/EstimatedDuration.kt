package mystery.game.backend.shared.casecontent

private const val MIN_MINUTES = 1
private const val MAX_MINUTES = 1440

@JvmInline
value class EstimatedDuration private constructor(val minutes: Int) {
    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): EstimatedDuration = if (raw in MIN_MINUTES..MAX_MINUTES) EstimatedDuration(raw) else throw onInvalid()
    }
}
