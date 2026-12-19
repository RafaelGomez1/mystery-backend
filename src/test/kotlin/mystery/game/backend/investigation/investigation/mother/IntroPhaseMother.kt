package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.shared.mother.TestFaker
import java.time.OffsetDateTime

object IntroPhaseMother {
    fun random(): IntroPhase =
        when (TestFaker.faker.random.nextInt(0..2)) {
            0 -> notStarted()
            1 -> started()
            else -> finished()
        }

    private val FINISHED_AT: OffsetDateTime = OffsetDateTime.parse("2026-01-01T00:00:00Z")

    fun notStarted(): IntroPhase = IntroPhase.NotStarted

    fun started(at: OffsetDateTime = InvestigationMother.randomStartedAt()): IntroPhase = IntroPhase.Started(at)

    fun finished(at: OffsetDateTime = FINISHED_AT): IntroPhase = IntroPhase.Finished(at)
}
