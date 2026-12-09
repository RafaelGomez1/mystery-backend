package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed interface DisclosedChallenge {
    data class Question(val text: QuestionText, val solution: SolutionText?, val walkthrough: WalkthroughText?) : DisclosedChallenge

    data class CulpritSelection(val walkthrough: WalkthroughText?) : DisclosedChallenge
}

data class DisclosedStage(
    val id: StageId,
    val number: StageNumber,
    val title: StageTitle,
    val isLast: Boolean,
    val challenge: DisclosedChallenge,
    val hints: List<DisclosedHint>,
)

data class DisclosedHint(
    val number: HintNumber,
    val id: HintId,
    val text: HintText,
    val revealed: Boolean,
)
