package mystery.game.backend.investigation.investigation.domain

/** How many hints the user has used so far. Never negative. */
@JvmInline
value class HintCount private constructor(val value: Int) {
    fun next(): HintCount = HintCount(value + 1)

    companion object {
        fun zero(): HintCount = HintCount(0)

        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): HintCount {
            if (raw < 0) throw onInvalid()
            return HintCount(raw)
        }
    }
}
