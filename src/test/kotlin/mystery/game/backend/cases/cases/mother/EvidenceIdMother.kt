package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.EvidenceId
import java.util.UUID

object EvidenceIdMother {
    fun random(): EvidenceId = of(UUID.randomUUID().toString())

    fun of(raw: String): EvidenceId = EvidenceId.createOrElse(raw) { error("Invalid test evidence id: $raw") }

    fun named(label: String): EvidenceId = of(raw(label))

    fun raw(label: String): String = UUID.nameUUIDFromBytes(label.toByteArray()).toString()
}
