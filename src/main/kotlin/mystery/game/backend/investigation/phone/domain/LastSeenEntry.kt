package mystery.game.backend.investigation.phone.domain

@JvmInline
value class LastSeenEntry private constructor(val value: Int) {
    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): LastSeenEntry = if (raw < 0) throw onInvalid() else LastSeenEntry(raw)
    }
}
