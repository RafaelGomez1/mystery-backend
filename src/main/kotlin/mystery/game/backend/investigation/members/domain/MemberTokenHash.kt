package mystery.game.backend.investigation.members.domain

@JvmInline
value class MemberTokenHash private constructor(val value: String) {
    companion object {
        private val SHA_256_HEX = Regex("[0-9a-f]{64}")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): MemberTokenHash = if (SHA_256_HEX.matches(raw)) MemberTokenHash(raw) else throw onInvalid()
    }
}
