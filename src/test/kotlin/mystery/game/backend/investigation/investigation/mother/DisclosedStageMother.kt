package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisclosedChallenge
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.DisclosedHint
import mystery.game.backend.investigation.investigation.domain.StageTitle
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object DisclosedStageMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        challenge: DisclosedChallenge = DisclosedChallengeMother.random(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage = DisclosedStage(id, number, title, challenge, hints)

    fun question(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        challenge: DisclosedChallenge.Question = DisclosedChallengeMother.question(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage = random(id, number, title, challenge, hints)

    fun culpritSelection(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        challenge: DisclosedChallenge.CulpritSelection = DisclosedChallengeMother.culpritSelection(),
        hints: List<DisclosedHint> = emptyList(),
    ): DisclosedStage = random(id, number, title, challenge, hints)
}
