package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

data class Stage(
    val id: StageId,
    val title: StageTitle,
    val challenge: Challenge,
    val hints: List<Hint>,
    val evidences: List<Evidence>,
)

data class Hint(
    val id: HintId,
    val text: HintText,
)

data class Evidence(
    val id: EvidenceId,
    val name: EvidenceName,
)

sealed interface Challenge {
    data class Question(val text: QuestionText, val solution: SolutionText) : Challenge

    data class CulpritSelection(val culprit: CharacterId, val walkthrough: WalkthroughText) : Challenge
}
