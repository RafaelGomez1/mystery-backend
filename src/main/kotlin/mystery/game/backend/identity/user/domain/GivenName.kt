package mystery.game.backend.identity.user.domain

@JvmInline
value class GivenName private constructor(val value: String) {
    companion object {
        const val MAX_LENGTH = 100

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): GivenName {
            val normalized = raw.trim()
            if (normalized.isEmpty() || normalized.length > MAX_LENGTH) throw onInvalid()
            return GivenName(normalized)
        }
    }
}
