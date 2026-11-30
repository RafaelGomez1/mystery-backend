package mystery.game.backend.investigation.investigation.domain

/** Opaque reference to a stage of the case. This context compares stages and never interprets them. */
@JvmInline
value class StageId private constructor(val value: String) {
    companion object {
        private const val MAX_LENGTH = 64
        private val WHITESPACE = Regex("\\s")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): StageId {
            val normalized = raw.trim()
            if (normalized.isEmpty() || normalized.length > MAX_LENGTH || WHITESPACE.containsMatchIn(normalized)) {
                throw onInvalid()
            }
            return StageId(normalized)
        }
    }
}
