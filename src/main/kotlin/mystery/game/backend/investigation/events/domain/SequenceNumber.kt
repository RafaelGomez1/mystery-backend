package mystery.game.backend.investigation.events.domain

@JvmInline
value class SequenceNumber private constructor(val value: Long) {
    fun next(): SequenceNumber = SequenceNumber(value + 1)

    companion object {
        fun first(): SequenceNumber = SequenceNumber(1)

        fun createOrElse(
            raw: Long,
            onInvalid: () -> Throwable,
        ): SequenceNumber = if (raw < 1) throw onInvalid() else SequenceNumber(raw)
    }
}
