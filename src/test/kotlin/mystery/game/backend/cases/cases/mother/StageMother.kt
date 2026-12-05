package mystery.game.backend.cases.cases.mother

import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.cases.cases.domain.Challenge
import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.Evidence
import mystery.game.backend.cases.cases.domain.Hint
import mystery.game.backend.cases.cases.domain.Stage
import mystery.game.backend.cases.cases.domain.StageTitle
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother

object StageMother {
    fun random(
        id: StageId = StageIdMother.random(),
        number: StageNumber = StageNumberMother.of(1),
        title: StageTitle = StageTitleMother.random(),
        challenge: Challenge = ChallengeMother.question(),
        hints: List<Hint> = HintMother.consecutive(2),
        evidences: List<Evidence> = listOf(EvidenceMother.random(), EvidenceMother.random()),
    ): Stage = Stage(id, number, title, challenge, hints, evidences)

    fun distinct(
        count: Int,
        culprit: CharacterId,
    ): List<Stage> =
        (1..count).map { index ->
            random(
                id = StageIdMother.of("stage-$index"),
                number = StageNumberMother.of(index),
                challenge = if (index == count) ChallengeMother.culpritSelection(culprit) else ChallengeMother.question(),
                hints =
                    listOf(
                        HintMother.random(id = HintIdMother.named("hint-$index-1"), number = HintNumberMother.of(1)),
                        HintMother.random(id = HintIdMother.named("hint-$index-2"), number = HintNumberMother.of(2)),
                    ),
                evidences =
                    listOf(
                        EvidenceMother.random(id = EvidenceIdMother.named("evidence-$index-1")),
                        EvidenceMother.random(id = EvidenceIdMother.named("evidence-$index-2")),
                    ),
            )
        }
}
