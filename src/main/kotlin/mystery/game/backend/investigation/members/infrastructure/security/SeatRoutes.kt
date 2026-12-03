package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.shared.rest.API_PREFIX

const val INVESTIGATION_ID_PARAMETER = "investigationId"

sealed interface InvestigationSource {
    data object InPath : InvestigationSource

    data object InQuery : InvestigationSource
}

data class SeatRoute(
    val pattern: String,
    val investigationSource: InvestigationSource,
)

val SEAT_ROUTES =
    listOf(
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/events", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/phone", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/evidences", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/cases/{caseId}/characters", InvestigationSource.InQuery),
    )
