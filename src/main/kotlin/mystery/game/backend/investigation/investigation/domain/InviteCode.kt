package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class InviteCode private constructor(val value: String) {
    override fun toString(): String = "InviteCode(***)"

    companion object {
        const val MAX_LENGTH = 512

        private val ALLOWED = Regex("^[A-Za-z0-9._-]+$")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): InviteCode = if (raw.length <= MAX_LENGTH && ALLOWED.matches(raw)) InviteCode(raw) else throw onInvalid()
    }
}
