package mystery.game.backend.shared.id

@JvmInline
value class StageNumber private constructor(val value: Int) : Comparable<StageNumber> {
    fun next(): StageNumber = StageNumber(value + 1)

    override fun compareTo(other: StageNumber): Int = value.compareTo(other.value)

    companion object {
        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): StageNumber = if (raw < 1) throw onInvalid() else StageNumber(raw)
    }
}
