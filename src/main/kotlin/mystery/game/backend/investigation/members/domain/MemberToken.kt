package mystery.game.backend.investigation.members.domain

import java.security.MessageDigest

@JvmInline
value class MemberToken private constructor(val value: String) {
    fun hash(): MemberTokenHash {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return MemberTokenHash.createOrElse(hex) { IllegalStateException("SHA-256 produced an invalid hash") }
    }

    override fun toString(): String = "MemberToken(redacted)"

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): MemberToken = if (raw.isBlank()) throw onInvalid() else MemberToken(raw)
    }
}
