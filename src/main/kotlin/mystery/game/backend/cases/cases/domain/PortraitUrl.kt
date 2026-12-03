package mystery.game.backend.cases.cases.domain

@JvmInline
value class PortraitUrl private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): PortraitUrl = if (raw.isBlank()) throw onInvalid() else PortraitUrl(raw)
    }
}
