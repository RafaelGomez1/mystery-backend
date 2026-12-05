package mystery.game.backend.investigation.events.domain

@JvmInline
value class DetectiveName private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DetectiveName = if (raw.isBlank()) throw onInvalid() else DetectiveName(raw)
    }
}
