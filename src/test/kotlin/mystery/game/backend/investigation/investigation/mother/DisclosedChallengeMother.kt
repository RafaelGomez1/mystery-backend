package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisclosedChallenge
import mystery.game.backend.investigation.investigation.domain.QuestionText
import mystery.game.backend.investigation.investigation.domain.SolutionText
import mystery.game.backend.investigation.investigation.domain.WalkthroughText
import mystery.game.backend.shared.mother.TestFaker

object DisclosedChallengeMother {
    fun question(
        text: QuestionText = QuestionTextMother.random(),
        solution: SolutionText? = null,
        walkthrough: WalkthroughText? = null,
    ): DisclosedChallenge.Question = DisclosedChallenge.Question(text, solution, walkthrough)

    fun culpritSelection(walkthrough: WalkthroughText? = null): DisclosedChallenge.CulpritSelection =
        DisclosedChallenge.CulpritSelection(walkthrough)

    fun random(): DisclosedChallenge =
        if (TestFaker.faker.random.nextBoolean()) question() else culpritSelection()
}
