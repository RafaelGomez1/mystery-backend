package mystery.game.backend.investigation.investigation.infrastructure.rest.searchevidences

import mystery.game.backend.infrastructure.contract.InvestigationEvidenceResponse
import mystery.game.backend.investigation.investigation.application.searchevidences.EvidenceView
import mystery.game.backend.investigation.investigation.application.searchevidences.SearchEvidencesQuery
import mystery.game.backend.shared.security.ParticipantAuthentication
import java.util.UUID

class SearchEvidencesApiMapper {
    fun toQuery(
        investigationId: String,
        participant: ParticipantAuthentication,
    ): SearchEvidencesQuery = SearchEvidencesQuery(investigationId = investigationId, ownerId = participant.ownerId)

    fun toResponse(evidences: List<EvidenceView>): List<InvestigationEvidenceResponse> =
        evidences.map {
            InvestigationEvidenceResponse(
                id = UUID.fromString(it.id),
                name = it.name,
                stageId = it.stageId,
                stageNumber = it.stageNumber,
                documentUrl = it.documentUrl,
            )
        }
}
