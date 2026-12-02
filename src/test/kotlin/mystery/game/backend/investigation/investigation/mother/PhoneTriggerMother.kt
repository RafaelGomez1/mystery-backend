package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother

object PhoneTriggerMother {
    fun stageUnlocked(stage: StageId = StageIdMother.random()): PhoneTrigger.StageUnlocked = PhoneTrigger.StageUnlocked(stage)

    fun hintRevealed(
        stage: StageId = StageIdMother.random(),
        hint: HintId = HintIdMother.random(),
    ): PhoneTrigger.HintRevealed = PhoneTrigger.HintRevealed(stage, hint)

    fun solutionRevealed(stage: StageId = StageIdMother.random()): PhoneTrigger.SolutionRevealed =
        PhoneTrigger.SolutionRevealed(stage)

    fun random(): PhoneTrigger = stageUnlocked()
}
