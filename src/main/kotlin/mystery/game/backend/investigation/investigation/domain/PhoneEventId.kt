package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class PhoneEventId private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): PhoneEventId = if (raw.isBlank()) throw onInvalid() else PhoneEventId(raw)
    }
}
