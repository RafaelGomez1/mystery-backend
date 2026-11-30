package mystery.game.backend.investigation.investigation.domain

import java.util.UUID

@JvmInline
value class CaseId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CaseId {
            val parsed = parse(raw) ?: throw onInvalid()
            return CaseId(parsed)
        }

        fun from(uuid: UUID): CaseId = CaseId(uuid)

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
