package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

data class RevealedHint(
    val stage: StageId,
    val hint: HintId,
)
