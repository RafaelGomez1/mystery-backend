package mystery.game.backend.investigation.investigation.application.findculprit

import mystery.game.backend.investigation.investigation.domain.CharacterOutline
import mystery.game.backend.investigation.investigation.domain.WalkthroughText

data class CulpritReveal(
    val culprit: CharacterOutline,
    val walkthrough: WalkthroughText,
)
