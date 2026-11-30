package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CaseId
import java.util.UUID

object CaseIdMother {
    fun random(): CaseId = of(UUID.randomUUID().toString())

    fun of(raw: String): CaseId = CaseId.createOrElse(raw) { error("Invalid test case id: $raw") }
}
