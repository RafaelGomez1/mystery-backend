package mystery.game.backend.investigation.phone.domain

@JvmInline
value class PhoneEntryNumber private constructor(val value: Int) {
    fun next(): PhoneEntryNumber = PhoneEntryNumber(value + 1)

    companion object {
        fun first(): PhoneEntryNumber = PhoneEntryNumber(1)

        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): PhoneEntryNumber = if (raw < 1) throw onInvalid() else PhoneEntryNumber(raw)
    }
}
