package mystery.game.backend.shared.id

import java.util.UUID

/** Identifies a user across contexts. The caller of [createOrElse] chooses the error to throw. */
@JvmInline
value class UserId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): UserId {
            val parsed = parse(raw) ?: throw onInvalid()
            return UserId(parsed)
        }

        fun from(uuid: UUID): UserId = UserId(uuid)

        private fun parse(raw: String): UUID? {
            val candidate = raw.trim()
            val parsed =
                try {
                    UUID.fromString(candidate)
                } catch (_: IllegalArgumentException) {
                    return null
                }
            return parsed.takeIf { it.toString() == candidate.lowercase() }
        }
    }
}
