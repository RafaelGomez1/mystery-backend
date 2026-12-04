package mystery.game.backend.investigation.phone.domain

@JvmInline
value class AudioUrl private constructor(val value: String) {
    override fun toString(): String = "AudioUrl(<signed>)"

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): AudioUrl = if (raw.isBlank()) throw onInvalid() else AudioUrl(raw)
    }
}
