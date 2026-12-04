package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.ChallengeOutline
import mystery.game.backend.investigation.investigation.domain.QuestionText
import mystery.game.backend.investigation.investigation.domain.SolutionText
import mystery.game.backend.investigation.investigation.domain.WalkthroughText
import mystery.game.backend.shared.mother.TestFaker

object ChallengeOutlineMother {
    fun question(
        text: QuestionText = QuestionTextMother.random(),
        solution: SolutionText = SolutionTextMother.random(),
    ): ChallengeOutline.Question = ChallengeOutline.Question(text, solution)

    fun culpritSelection(
        walkthrough: WalkthroughText = WalkthroughTextMother.random(),
    ): ChallengeOutline.CulpritSelection = ChallengeOutline.CulpritSelection(walkthrough)

    fun random(): ChallengeOutline = if (TestFaker.faker.random.nextBoolean()) question() else culpritSelection()
}
