package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class WalkthroughText private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): WalkthroughText = if (raw.isBlank()) throw onInvalid() else WalkthroughText(raw)
    }
}
