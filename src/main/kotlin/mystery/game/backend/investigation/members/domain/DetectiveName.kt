package mystery.game.backend.investigation.members.domain

@JvmInline
value class DetectiveName private constructor(val value: String) {
    companion object {
        const val MAX_LENGTH = 40

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DetectiveName = if (raw.isNotBlank() && raw.length <= MAX_LENGTH) DetectiveName(raw) else throw onInvalid()
    }
}
