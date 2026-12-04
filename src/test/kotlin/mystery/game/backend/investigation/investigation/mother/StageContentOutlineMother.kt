package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.ChallengeOutline
import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.StageContentOutline
import mystery.game.backend.investigation.investigation.domain.StageTitle
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object StageContentOutlineMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.of(1),
        title: StageTitle = StageTitleMother.random(),
        challenge: ChallengeOutline = ChallengeOutlineMother.question(),
        hints: List<HintOutline> = listOf(HintOutlineMother.random(), HintOutlineMother.random()),
    ): StageContentOutline = StageContentOutline(id, number, title, challenge, hints)
}
