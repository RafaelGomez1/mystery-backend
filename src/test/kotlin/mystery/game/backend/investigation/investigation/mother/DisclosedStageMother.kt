package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisclosedChallenge
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.DisclosedHint
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.StageTitle
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.TestFaker

object DisclosedStageMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        isLast: Boolean = TestFaker.faker.random.nextBoolean(),
        challenge: DisclosedChallenge = DisclosedChallengeMother.random(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage.Challenge = DisclosedStage.Challenge(id, number, title, isLast, challenge, hints)

    fun question(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        isLast: Boolean = TestFaker.faker.random.nextBoolean(),
        challenge: DisclosedChallenge.Question = DisclosedChallengeMother.question(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage.Challenge = random(id, number, title, isLast, challenge, hints)

    fun culpritSelection(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        isLast: Boolean = TestFaker.faker.random.nextBoolean(),
        challenge: DisclosedChallenge.CulpritSelection = DisclosedChallengeMother.culpritSelection(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage.Challenge = random(id, number, title, isLast, challenge, hints)

    fun intro(
        id: StageId = StageIdMother.random(),
        title: StageTitle = StageTitleMother.random(),
        phase: IntroPhase = IntroPhaseMother.notStarted(),
    ): DisclosedStage.Intro = DisclosedStage.Intro(id, title, phase)
}
