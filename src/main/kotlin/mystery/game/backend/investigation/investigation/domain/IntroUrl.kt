package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class IntroUrl private constructor(val value: String) {
    override fun toString(): String = "IntroUrl(<signed>)"

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): IntroUrl = if (raw.isBlank()) throw onInvalid() else IntroUrl(raw)
    }
}
