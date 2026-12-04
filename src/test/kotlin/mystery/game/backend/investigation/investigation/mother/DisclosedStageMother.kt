package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.DisclosedChallenge
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.HintOutline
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
        revealedHints: List<HintOutline> = emptyList(),
    ): DisclosedStage = DisclosedStage(id, number, title, challenge, revealedHints)

    fun question(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        challenge: DisclosedChallenge.Question = DisclosedChallengeMother.question(),
        revealedHints: List<HintOutline> = emptyList(),
    ): DisclosedStage = random(id, number, title, challenge, revealedHints)

    fun culpritSelection(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.random(),
        title: StageTitle = StageTitleMother.random(),
        challenge: DisclosedChallenge.CulpritSelection = DisclosedChallengeMother.culpritSelection(),
        revealedHints: List<HintOutline> = emptyList(),
    ): DisclosedStage = random(id, number, title, challenge, revealedHints)
}
