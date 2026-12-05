package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.RevealedHint

object ProgressMother {
    fun random(
        currentStage: StageId = StageIdMother.random(),
        hintsUsed: HintCount = HintCountMother.random(),
        revealedHints: Set<RevealedHint> = emptySet(),
        revealedSolutions: Set<StageId> = emptySet(),
        failedAccusations: FailedAccusations = FailedAccusationsMother.none(),
    ): Progress = Progress(currentStage, hintsUsed, failedAccusations, revealedHints, revealedSolutions)
}
