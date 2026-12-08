package mystery.game.backend.investigation.phone.infrastructure.rest.search

import mystery.game.backend.infrastructure.api.SearchPhoneEntriesApi
import mystery.game.backend.infrastructure.contract.PhoneEntriesResponse
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchPhoneEntriesController(
    private val handler: SearchPhoneEntriesQueryHandler,
) : SearchPhoneEntriesApi {
    private val mapper = SearchPhoneEntriesApiMapper()

    override suspend fun searchPhoneEntries(
        investigationId: String,
        seat: String,
        after: Int?,
        limit: Int?,
    ): PhoneEntriesResponse {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        return mapper.toResponse(handler.handle(mapper.toQuery(participant, after, limit)))
    }
}
