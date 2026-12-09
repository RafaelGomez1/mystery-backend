package mystery.game.backend.shared.casecontent

@JvmInline
value class CharacterName private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CharacterName = if (raw.isBlank()) throw onInvalid() else CharacterName(raw)
    }
}
