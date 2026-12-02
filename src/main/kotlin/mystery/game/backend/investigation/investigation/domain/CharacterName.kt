package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class CharacterName private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CharacterName = if (raw.isBlank()) throw onInvalid() else CharacterName(raw)
    }
}
