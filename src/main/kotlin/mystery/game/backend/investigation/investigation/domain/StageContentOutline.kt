package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed interface ChallengeOutline {
    data class Question(val text: QuestionText, val solution: SolutionText, val walkthrough: WalkthroughText?) : ChallengeOutline

    data class CulpritSelection(val walkthrough: WalkthroughText) : ChallengeOutline
}

data class StageContentOutline(
    val id: StageId,
    val number: StageNumber,
    val title: StageTitle,
    val challenge: ChallengeOutline,
)
