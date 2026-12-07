package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.shared.mother.TestFaker
import java.time.OffsetDateTime

object AccusationPhaseMother {
    fun random(): AccusationPhase = if (TestFaker.faker.random.nextBoolean()) notStarted() else started()

    fun notStarted(): AccusationPhase = AccusationPhase.NotStarted

    fun started(at: OffsetDateTime = InvestigationMother.randomStartedAt()): AccusationPhase = AccusationPhase.Started(at)
}
