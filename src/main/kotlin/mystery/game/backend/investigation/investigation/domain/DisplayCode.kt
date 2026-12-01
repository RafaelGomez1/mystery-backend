package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class DisplayCode private constructor(val value: String) {
    companion object {
        const val LENGTH = 8

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DisplayCode = if (raw.length == LENGTH && raw.all { it in '0'..'9' }) DisplayCode(raw) else throw onInvalid()
    }
}
