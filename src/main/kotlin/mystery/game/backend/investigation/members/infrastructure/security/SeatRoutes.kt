package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.shared.rest.API_PREFIX
import mystery.game.backend.shared.security.ParticipantRole
import org.springframework.http.HttpMethod

const val INVESTIGATION_ID_PARAMETER = "investigationId"

const val SEAT_PARAMETER = "seat"

sealed interface InvestigationSource {
    data object InPath : InvestigationSource

    data object InQuery : InvestigationSource
}

data class SeatRoute(
    val pattern: String,
    val investigationSource: InvestigationSource,
    val roles: Set<ParticipantRole> = ParticipantRole.entries.toSet(),
    val method: HttpMethod = HttpMethod.GET,
) {
    val methods: List<HttpMethod> = if (method == HttpMethod.GET) listOf(HttpMethod.GET, HttpMethod.HEAD) else listOf(method)
}

val SEAT_ROUTES =
    listOf(
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/events", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/phone", InvestigationSource.InPath, setOf(ParticipantRole.DISPLAY)),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/intro", InvestigationSource.InPath, setOf(ParticipantRole.DISPLAY)),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/evidences", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/culprit", InvestigationSource.InPath),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/board", InvestigationSource.InPath, setOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD)),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/members", InvestigationSource.InPath, setOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD)),
        SeatRoute("$API_PREFIX/cases/{caseId}/characters", InvestigationSource.InQuery),
        SeatRoute("$API_PREFIX/investigations/{$INVESTIGATION_ID_PARAMETER}/intro/finish", InvestigationSource.InPath, setOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD), HttpMethod.POST),
    )
