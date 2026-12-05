package mystery.game.backend.investigation.members.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.application.search.SearchMembersQuery
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.rest.MemberResponseMapper

class SearchMembersApiMapper {
    private val responses = MemberResponseMapper()

    fun toQuery(
        investigationId: String,
        ownerId: String,
    ): SearchMembersQuery = SearchMembersQuery(investigationId, ownerId)

    fun toResponse(member: Member): MemberResponse = responses.toResponse(member)
}
