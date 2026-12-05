package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class FailedAccusations private constructor(val value: Int) {
    fun next(): FailedAccusations {
        check(!isExhausted()) { "No accusation attempts left" }
        return FailedAccusations(value + 1)
    }

    fun isExhausted(): Boolean = value == MAX_ACCUSATION_ATTEMPTS

    fun attemptsLeft(): AttemptsLeft = AttemptsLeft.after(this)

    companion object {
        const val MAX_ACCUSATION_ATTEMPTS = 3

        fun none(): FailedAccusations = FailedAccusations(0)

        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): FailedAccusations {
            if (raw < 0 || raw > MAX_ACCUSATION_ATTEMPTS) throw onInvalid()
            return FailedAccusations(raw)
        }
    }
}
