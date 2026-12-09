package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.QuestionText
import mystery.game.backend.shared.casecontent.SolutionText
import mystery.game.backend.shared.casecontent.WalkthroughText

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
