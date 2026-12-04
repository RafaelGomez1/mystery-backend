package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import java.time.OffsetDateTime

object InvestigationStatusMother {
    fun ongoing(since: OffsetDateTime = InvestigationMother.randomStartedAt()): InvestigationStatus.Ongoing =
        InvestigationStatus.Ongoing(since)

    fun solved(at: OffsetDateTime = InvestigationMother.randomStartedAt()): InvestigationStatus.Solved =
        InvestigationStatus.Solved(at)
}
