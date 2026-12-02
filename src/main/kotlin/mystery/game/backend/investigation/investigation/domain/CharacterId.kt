package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class CharacterId private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CharacterId = if (raw.isBlank()) throw onInvalid() else CharacterId(raw)
    }
}
