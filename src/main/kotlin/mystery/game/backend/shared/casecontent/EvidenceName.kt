package mystery.game.backend.shared.casecontent

@JvmInline
value class EvidenceName private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): EvidenceName = if (raw.isBlank()) throw onInvalid() else EvidenceName(raw)
    }
}
