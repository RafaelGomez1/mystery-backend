package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.InvestigationId
import java.util.UUID

object InvestigationIdMother {
    fun random(): InvestigationId = of(UUID.randomUUID().toString())

    fun of(raw: String): InvestigationId =
        InvestigationId.createOrElse(raw) { error("Invalid test investigation id: $raw") }
}
