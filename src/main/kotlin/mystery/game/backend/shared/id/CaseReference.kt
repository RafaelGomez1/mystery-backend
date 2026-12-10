package mystery.game.backend.shared.id

@JvmInline
value class CaseReference private constructor(val value: String) {
    companion object {
        private val FORMAT = Regex("[A-Z0-9]{8}")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CaseReference = if (FORMAT.matches(raw)) CaseReference(raw) else throw onInvalid()
    }
}
