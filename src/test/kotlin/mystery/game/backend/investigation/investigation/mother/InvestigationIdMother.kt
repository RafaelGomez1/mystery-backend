package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.InvestigationId
import java.util.UUID

object InvestigationIdMother {
    fun random(): InvestigationId = of(UUID.randomUUID().toString())

    fun of(raw: String): InvestigationId =
        InvestigationId.createOrElse(raw) { error("Invalid test investigation id: $raw") }
}
