package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class AttemptsLeft private constructor(val value: Int) {
    companion object {
        fun after(failed: FailedAccusations): AttemptsLeft = AttemptsLeft(FailedAccusations.MAX_ACCUSATION_ATTEMPTS - failed.value)
    }
}
