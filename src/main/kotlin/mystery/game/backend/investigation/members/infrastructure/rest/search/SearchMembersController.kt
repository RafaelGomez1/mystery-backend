package mystery.game.backend.investigation.members.infrastructure.rest.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.infrastructure.api.SearchMembersApi
import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchMembersController(
    private val handler: SearchMembersQueryHandler,
) : SearchMembersApi {
    private val mapper = SearchMembersApiMapper()

    override fun searchMembers(
        investigationId: String,
        seat: String,
    ): Flow<MemberResponse> =
        flow {
            val participant = authenticatedParticipant()
            check(participant.investigationId == canonicalUuid(investigationId)) {
                "The authenticated seat belongs to another investigation than the requested one"
            }
            handler.handle(mapper.toQuery(participant.investigationId, participant.ownerId)).forEach { emit(mapper.toResponse(it)) }
        }
}
