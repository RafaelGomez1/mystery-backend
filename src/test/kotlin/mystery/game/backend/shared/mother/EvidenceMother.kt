package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Evidence
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.casecontent.EvidenceName

object EvidenceMother {
    fun random(
        id: EvidenceId = EvidenceIdMother.random(),
        name: EvidenceName = EvidenceNameMother.random(),
    ): Evidence = Evidence(id, name)
}
