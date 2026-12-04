package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed interface DisclosedChallenge {
    data class Question(val text: QuestionText, val solution: SolutionText?) : DisclosedChallenge

    data class CulpritSelection(val walkthrough: WalkthroughText?) : DisclosedChallenge
}

data class DisclosedStage(
    val id: StageId,
    val number: StageNumber,
    val title: StageTitle,
    val challenge: DisclosedChallenge,
    val revealedHints: List<HintOutline>,
)
