package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class DocumentUrl private constructor(val value: String) {
    override fun toString(): String = "DocumentUrl(<signed>)"

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DocumentUrl = if (raw.isBlank()) throw onInvalid() else DocumentUrl(raw)
    }
}
