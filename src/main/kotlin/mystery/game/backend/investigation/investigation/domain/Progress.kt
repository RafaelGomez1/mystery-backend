package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId

data class Progress(
    val currentStage: StageId,
    val hintsUsed: HintCount,
    val revealedHints: Set<RevealedHint> = emptySet(),
    val revealedSolutions: Set<StageId> = emptySet(),
)
