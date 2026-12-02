package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.HintId
import java.util.UUID

object HintIdMother {
    fun random(): HintId = of(UUID.randomUUID().toString())

    fun of(raw: String): HintId = HintId.createOrElse(raw) { error("Invalid test hint: $raw") }

    fun named(label: String): HintId = of(raw(label))

    fun raw(label: String): String = UUID.nameUUIDFromBytes(label.toByteArray()).toString()
}
