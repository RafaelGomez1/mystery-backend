package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.id.StageId

object TriggerMother {
    fun stageUnlocked(stage: StageId): Trigger.StageUnlocked = Trigger.StageUnlocked(stage)

    fun hintRevealed(
        stage: StageId,
        hint: HintId,
    ): Trigger.HintRevealed = Trigger.HintRevealed(stage, hint)

    fun solutionRevealed(stage: StageId): Trigger.SolutionRevealed = Trigger.SolutionRevealed(stage)
}
