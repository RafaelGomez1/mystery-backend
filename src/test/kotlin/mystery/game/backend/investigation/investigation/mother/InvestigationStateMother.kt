package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.application.find.InvestigationState
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.domain.AttemptsLeft
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.TestFaker
import java.time.OffsetDateTime

object InvestigationStateMother {
    fun random(
        id: InvestigationId = InvestigationIdMother.random(),
        caseId: CaseId = CaseIdMother.random(),
        startedAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
        status: InvestigationStatus = InvestigationStatusMother.ongoing(InvestigationMother.onOrAfter(startedAt)),
        hintsUsed: HintCount = HintCountMother.random(),
        accusationAttemptsLeft: AttemptsLeft = FailedAccusationsMother.random().attemptsLeft(),
        accusation: AccusationPhase = AccusationPhaseMother.random(),
        accusedCharacters: List<CharacterId> = emptyList(),
        stage: DisclosedStage.Challenge = DisclosedStageMother.random(),
        totalStages: Int = TestFaker.faker.random.nextInt(1..20),
    ): InvestigationState = InvestigationState(id, caseId, status, startedAt, hintsUsed, accusationAttemptsLeft, accusation, accusedCharacters, stage, totalStages)
}
