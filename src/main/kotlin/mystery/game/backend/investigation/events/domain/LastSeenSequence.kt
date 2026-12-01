package mystery.game.backend.investigation.events.domain

@JvmInline
value class LastSeenSequence private constructor(val value: Long) {
    companion object {
        fun none(): LastSeenSequence = LastSeenSequence(0)

        fun of(sequence: SequenceNumber): LastSeenSequence = LastSeenSequence(sequence.value)

        fun createOrElse(
            raw: Long,
            onInvalid: () -> Throwable,
        ): LastSeenSequence = if (raw < 0) throw onInvalid() else LastSeenSequence(raw)
    }
}
