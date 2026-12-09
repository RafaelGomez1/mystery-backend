package mystery.game.backend.cases.catalogue.domain

import java.time.OffsetDateTime

sealed interface Availability {
    data object Draft : Availability

    data class Live(val since: OffsetDateTime) : Availability

    data class Deleted(val at: OffsetDateTime) : Availability
}
