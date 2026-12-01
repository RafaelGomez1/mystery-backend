package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.Progress

object ProgressMother {
    fun random(
        currentStage: StageId = StageIdMother.random(),
        hintsUsed: HintCount = HintCountMother.random(),
    ): Progress = Progress(currentStage, hintsUsed)
}
