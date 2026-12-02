package mystery.game.backend.investigation.members.application.search

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class SearchMembersQueryHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
) {
    private val searcher = MembersSearcher(members, investigations)

    suspend fun handle(query: SearchMembersQuery): List<Member> {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val userId = UserId.createOrElse(query.userId) { InvalidUserId(query.userId) }
        return searcher(investigationId, userId)
    }
}
