package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.investigation.investigation.domain.StageHints

object ProgressMother {
    fun random(
        currentStage: StageId = StageIdMother.random(),
        stageHints: StageHints = StageHintsMother.random(),
        hintsUsed: HintCount = HintCountMother.random(),
        revealedHints: Set<RevealedHint> = emptySet(),
        revealedSolutions: Set<StageId> = emptySet(),
        failedAccusations: FailedAccusations = FailedAccusationsMother.none(),
        intro: IntroPhase = IntroPhaseMother.finished(),
        accusation: AccusationPhase = AccusationPhaseMother.notStarted(),
        accusedCharacters: List<CharacterId> = emptyList(),
    ): Progress = Progress(currentStage, stageHints, hintsUsed, failedAccusations, intro, revealedHints, revealedSolutions, accusation, accusedCharacters)
}
