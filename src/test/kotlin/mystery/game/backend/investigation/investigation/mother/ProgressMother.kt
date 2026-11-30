package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.StageId

object ProgressMother {
    fun random(
        currentStage: StageId = StageIdMother.random(),
        hintsUsed: HintCount = HintCountMother.random(),
    ): Progress = Progress(currentStage, hintsUsed)
}
