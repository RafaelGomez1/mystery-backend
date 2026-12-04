package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

data class HintOutline(
    val id: HintId,
    val text: HintText,
)

sealed interface ChallengeOutline {
    data class Question(val text: QuestionText, val solution: SolutionText) : ChallengeOutline

    data class CulpritSelection(val walkthrough: WalkthroughText) : ChallengeOutline
}

data class StageContentOutline(
    val id: StageId,
    val number: StageNumber,
    val title: StageTitle,
    val challenge: ChallengeOutline,
    val hints: List<HintOutline>,
)
