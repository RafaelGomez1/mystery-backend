package mystery.game.backend.shared.casecontent

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.EvidenceId

data class Stage(
    val id: StageId,
    val number: StageNumber,
    val title: StageTitle,
    val challenge: Challenge,
    val hints: List<Hint>,
    val evidences: List<Evidence>,
)

data class Hint(
    val id: HintId,
    val number: HintNumber,
    val text: HintText,
)

data class Evidence(
    val id: EvidenceId,
    val name: EvidenceName,
)

data class StageEvidence(
    val stage: StageId,
    val number: StageNumber,
    val evidence: Evidence,
)

sealed interface Challenge {
    data class Question(val text: QuestionText, val solution: SolutionText, val walkthrough: WalkthroughText?) : Challenge

    data class CulpritSelection(val culprit: CharacterId, val walkthrough: WalkthroughText) : Challenge
}
