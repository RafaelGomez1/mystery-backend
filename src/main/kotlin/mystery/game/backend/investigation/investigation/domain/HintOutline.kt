package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber

data class HintOutline(
    val number: HintNumber,
    val id: HintId,
    val text: HintText,
)
