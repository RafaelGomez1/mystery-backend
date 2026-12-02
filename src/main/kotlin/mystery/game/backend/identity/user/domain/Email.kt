package mystery.game.backend.identity.user.domain

@JvmInline
value class Email private constructor(val value: String) {
    companion object {
        const val MAX_LENGTH = 254
        private val SHAPE = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): Email {
            val normalized = raw.trim().lowercase()
            if (normalized.length > MAX_LENGTH || !SHAPE.matches(normalized)) throw onInvalid()
            return Email(normalized)
        }
    }
}
