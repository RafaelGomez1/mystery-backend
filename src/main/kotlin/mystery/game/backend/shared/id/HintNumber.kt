package mystery.game.backend.shared.id

@JvmInline
value class HintNumber private constructor(val value: Int) : Comparable<HintNumber> {
    override fun compareTo(other: HintNumber): Int = value.compareTo(other.value)

    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): HintNumber = if (raw < 1) throw onInvalid() else HintNumber(raw)
    }
}
