package mystery.game.backend.investigation.events.domain

@JvmInline
value class ProgressVersion private constructor(val value: Long) {
    companion object {
        fun createOrElse(
            raw: Long,
            onInvalid: () -> Throwable,
        ): ProgressVersion = if (raw < 0) throw onInvalid() else ProgressVersion(raw)
    }
}
