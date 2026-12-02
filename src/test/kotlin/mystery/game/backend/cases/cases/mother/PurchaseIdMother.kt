package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.PurchaseId
import java.util.UUID

object PurchaseIdMother {
    fun random(): PurchaseId = of(UUID.randomUUID().toString())

    fun of(raw: String): PurchaseId = PurchaseId.createOrElse(raw) { error("Invalid test PurchaseId: $raw") }
}
