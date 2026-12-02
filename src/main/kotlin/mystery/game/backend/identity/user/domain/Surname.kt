package mystery.game.backend.identity.user.domain

@JvmInline
value class Surname private constructor(val value: String) {
    companion object {
        const val MAX_LENGTH = 100

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): Surname {
            val normalized = raw.trim()
            if (normalized.isEmpty() || normalized.length > MAX_LENGTH) throw onInvalid()
            return Surname(normalized)
        }
    }
}
