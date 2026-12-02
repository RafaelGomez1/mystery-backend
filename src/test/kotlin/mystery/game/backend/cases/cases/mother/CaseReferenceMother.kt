package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.CaseReference
import java.util.UUID

object CaseReferenceMother {
    fun random(): CaseReference = of(UUID.randomUUID().toString())

    fun of(raw: String): CaseReference = CaseReference.createOrElse(raw) { error("Invalid test CaseReference: $raw") }
}
