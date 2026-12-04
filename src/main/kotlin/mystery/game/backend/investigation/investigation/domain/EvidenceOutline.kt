package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

data class EvidenceOutline(
    val stage: StageId,
    val number: StageNumber,
    val id: EvidenceId,
    val name: EvidenceName,
    val documentUrl: DocumentUrl,
)
