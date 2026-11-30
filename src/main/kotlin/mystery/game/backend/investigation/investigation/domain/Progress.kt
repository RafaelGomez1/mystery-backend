package mystery.game.backend.investigation.investigation.domain

data class Progress(
    val currentStage: StageId,
    val hintsUsed: HintCount,
)
