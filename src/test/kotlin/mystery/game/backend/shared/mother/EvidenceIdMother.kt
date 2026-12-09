package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.EvidenceId
import java.util.UUID

object EvidenceIdMother {
    fun random(): EvidenceId = of(UUID.randomUUID().toString())

    fun of(raw: String): EvidenceId = EvidenceId.createOrElse(raw) { error("Invalid test evidence id: $raw") }

    fun named(label: String): EvidenceId = of(raw(label))

    fun raw(label: String): String = UUID.nameUUIDFromBytes(label.toByteArray()).toString()
}
