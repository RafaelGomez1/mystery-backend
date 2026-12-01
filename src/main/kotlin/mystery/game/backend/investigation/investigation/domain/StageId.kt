package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class StageId private constructor(val value: String) {
    companion object {
        fun first(): StageId = StageId("1")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): StageId = if (raw.isBlank()) throw onInvalid() else StageId(raw)
    }
}
