package mystery.game.backend.investigation.investigation.application.find

import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.AttemptsLeft
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

data class InvestigationState(
    val id: InvestigationId,
    val caseId: CaseId,
    val status: InvestigationStatus,
    val startedAt: OffsetDateTime,
    val hintsUsed: HintCount,
    val accusationAttemptsLeft: AttemptsLeft,
    val accusation: AccusationPhase,
    val accusedCharacters: List<CharacterId>,
    val stage: DisclosedStage.Challenge,
    val totalStages: Int,
)
