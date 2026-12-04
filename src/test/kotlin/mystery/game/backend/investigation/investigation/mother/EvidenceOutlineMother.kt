package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.investigation.investigation.domain.EvidenceId
import mystery.game.backend.investigation.investigation.domain.EvidenceName
import mystery.game.backend.investigation.investigation.domain.EvidenceOutline
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object EvidenceOutlineMother {
    fun random(
        stage: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        id: EvidenceId = EvidenceIdMother.random(),
        name: EvidenceName = EvidenceNameMother.random(),
        documentUrl: DocumentUrl = DocumentUrlMother.random(),
    ): EvidenceOutline = EvidenceOutline(stage, number, id, name, documentUrl)
}
