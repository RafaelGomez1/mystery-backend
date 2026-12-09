package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Challenge
import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.QuestionText
import mystery.game.backend.cases.cases.domain.SolutionText
import mystery.game.backend.cases.cases.domain.WalkthroughText

object ChallengeMother {
    fun question(
        text: QuestionText = QuestionTextMother.random(),
        solution: SolutionText = SolutionTextMother.random(),
        walkthrough: WalkthroughText? = WalkthroughTextMother.random(),
    ): Challenge.Question = Challenge.Question(text, solution, walkthrough)

    fun culpritSelection(
        culprit: CharacterId = CharacterIdMother.random(),
        walkthrough: WalkthroughText = WalkthroughTextMother.random(),
    ): Challenge.CulpritSelection = Challenge.CulpritSelection(culprit, walkthrough)
}
