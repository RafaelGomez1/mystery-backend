package mystery.game.backend.investigation.investigation.domain

import java.time.OffsetDateTime

sealed interface IntroPhase {
    data object NotStarted : IntroPhase

    data class Started(val at: OffsetDateTime) : IntroPhase

    data class Finished(val at: OffsetDateTime) : IntroPhase
}
