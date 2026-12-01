package mystery.game.backend.investigation.members.infrastructure.rest.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.infrastructure.api.SearchMembersApi
import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchMembersController(
    private val handler: SearchMembersQueryHandler,
) : SearchMembersApi {
    private val mapper = SearchMembersApiMapper()

    override fun searchMembers(investigationId: String): Flow<MemberResponse> =
        flow { handler.handle(mapper.toQuery(investigationId)).forEach { emit(mapper.toResponse(it)) } }
}
