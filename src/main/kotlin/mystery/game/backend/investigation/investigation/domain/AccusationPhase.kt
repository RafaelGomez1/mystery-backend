package mystery.game.backend.investigation.investigation.domain

import java.time.OffsetDateTime

sealed interface AccusationPhase {
    data object NotStarted : AccusationPhase

    data class Started(val at: OffsetDateTime) : AccusationPhase
}
