package mystery.game.backend.investigation.events.domain

@JvmInline
value class PhoneEntryNumber private constructor(val value: Int) {
    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): PhoneEntryNumber = if (raw < 1) throw onInvalid() else PhoneEntryNumber(raw)
    }
}
