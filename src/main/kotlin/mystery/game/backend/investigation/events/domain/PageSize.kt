package mystery.game.backend.investigation.events.domain

@JvmInline
value class PageSize private constructor(val value: Int) {
    companion object {
        const val MAX = 100

        fun createOrElse(
            raw: Int,
            onInvalid: () -> Throwable,
        ): PageSize = if (raw !in 1..MAX) throw onInvalid() else PageSize(raw)
    }
}
