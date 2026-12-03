package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Evidence
import mystery.game.backend.cases.cases.domain.EvidenceId
import mystery.game.backend.cases.cases.domain.EvidenceName

object EvidenceMother {
    fun random(
        id: EvidenceId = EvidenceIdMother.random(),
        name: EvidenceName = EvidenceNameMother.random(),
    ): Evidence = Evidence(id, name)
}
