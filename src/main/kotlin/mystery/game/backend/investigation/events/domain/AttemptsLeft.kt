package mystery.game.backend.investigation.events.domain

@JvmInline
value class AttemptsLeft private constructor(val value: Int) {
    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): AttemptsLeft = if (raw < 0) throw onInvalid() else AttemptsLeft(raw)
    }
}
