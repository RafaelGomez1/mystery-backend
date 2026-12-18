package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed interface DisclosedChallenge {
    data class Question(val text: QuestionText, val solution: SolutionText?, val walkthrough: WalkthroughText?) : DisclosedChallenge

    data class CulpritSelection(val walkthrough: WalkthroughText?) : DisclosedChallenge
}

sealed interface DisclosedStage {
    val id: StageId
    val title: StageTitle

    data class Intro(
        override val id: StageId,
        override val title: StageTitle,
        val phase: IntroPhase,
    ) : DisclosedStage

    data class Challenge(
        override val id: StageId,
        val number: StageNumber,
        override val title: StageTitle,
        val isLast: Boolean,
        val challenge: DisclosedChallenge,
        val hints: List<DisclosedHint>,
    ) : DisclosedStage
}

data class DisclosedHint(
    val number: HintNumber,
    val id: HintId,
    val text: HintText,
    val revealed: Boolean,
)
