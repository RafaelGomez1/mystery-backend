package mystery.game.backend.investigation.investigation.domain

import java.time.OffsetDateTime

sealed interface InvestigationStatus {
    data class Ongoing(val since: OffsetDateTime) : InvestigationStatus

    data class Paused(val at: OffsetDateTime) : InvestigationStatus

    data class Canceled(val at: OffsetDateTime) : InvestigationStatus

    data class Finished(val at: OffsetDateTime) : InvestigationStatus
}
