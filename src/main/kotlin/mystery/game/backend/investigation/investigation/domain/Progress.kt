package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId

data class Progress(
    val currentStage: StageId,
    val stageHints: StageHints,
    val hintsUsed: HintCount,
    val failedAccusations: FailedAccusations,
    val intro: IntroPhase,
    val revealedHints: Set<RevealedHint> = emptySet(),
    val revealedSolutions: Set<StageId> = emptySet(),
    val accusation: AccusationPhase = AccusationPhase.NotStarted,
    val accusedCharacters: List<CharacterId> = emptyList(),
)
