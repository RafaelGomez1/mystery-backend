package mystery.game.backend.investigation.investigation.infrastructure.rest.searchevidences

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.infrastructure.api.SearchEvidencesApi
import mystery.game.backend.infrastructure.contract.InvestigationEvidenceResponse
import mystery.game.backend.investigation.investigation.application.searchevidences.SearchEvidencesQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchEvidencesController(
    private val handler: SearchEvidencesQueryHandler,
) : SearchEvidencesApi {
    private val mapper = SearchEvidencesApiMapper()

    override fun searchEvidences(
        investigationId: String,
        seat: String,
    ): Flow<InvestigationEvidenceResponse> =
        flow {
            val participant = authenticatedParticipant()
            check(participant.investigationId == canonicalUuid(investigationId)) {
                "The authenticated seat belongs to another investigation than the requested one"
            }
            mapper.toResponse(handler.handle(mapper.toQuery(investigationId, participant))).forEach { emit(it) }
        }
}
