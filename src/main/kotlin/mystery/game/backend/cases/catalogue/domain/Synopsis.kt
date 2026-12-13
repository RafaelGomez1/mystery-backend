package mystery.game.backend.cases.catalogue.domain

private const val MAX_LENGTH = 2000

@JvmInline
value class Synopsis private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): Synopsis {
            val trimmed = raw.trim()
            return if (trimmed.isNotEmpty() && trimmed.length <= MAX_LENGTH) Synopsis(trimmed) else throw onInvalid()
        }
    }
}
