package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.ObjectKey
import java.util.UUID

object ObjectKeyMother {
    fun random(): ObjectKey = of("cases/${UUID.randomUUID()}.png")

    fun of(raw: String): ObjectKey = ObjectKey.createOrElse(raw) { error("Invalid test object key: $raw") }
}
