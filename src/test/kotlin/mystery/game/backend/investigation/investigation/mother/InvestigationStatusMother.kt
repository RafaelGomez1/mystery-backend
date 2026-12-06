package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import java.time.OffsetDateTime

object InvestigationStatusMother {
    fun ongoing(since: OffsetDateTime = InvestigationMother.randomStartedAt()): InvestigationStatus.Ongoing =
        InvestigationStatus.Ongoing(since)

    fun canceled(at: OffsetDateTime = InvestigationMother.randomStartedAt()): InvestigationStatus.Canceled =
        InvestigationStatus.Canceled(at)

    fun finished(at: OffsetDateTime = InvestigationMother.randomStartedAt()): InvestigationStatus.Finished =
        InvestigationStatus.Finished(at)
}
