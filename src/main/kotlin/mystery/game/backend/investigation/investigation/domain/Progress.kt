package mystery.game.backend.investigation.investigation.domain

/** Where the user is in the case and how many hints they have used. */
data class Progress(
    val currentStage: StageId,
    val hintsUsed: HintCount,
)
