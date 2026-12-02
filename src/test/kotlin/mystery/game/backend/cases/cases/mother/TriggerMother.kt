package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.HintId
import mystery.game.backend.cases.cases.domain.Trigger
import mystery.game.backend.shared.id.StageId

object TriggerMother {
    fun stageUnlocked(stage: StageId): Trigger.StageUnlocked = Trigger.StageUnlocked(stage)

    fun hintRevealed(
        stage: StageId,
        hint: HintId,
    ): Trigger.HintRevealed = Trigger.HintRevealed(stage, hint)

    fun solutionRevealed(stage: StageId): Trigger.SolutionRevealed = Trigger.SolutionRevealed(stage)
}
