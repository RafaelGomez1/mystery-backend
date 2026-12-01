package mystery.game.backend.investigation.members.application.search

import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class SearchMembersQueryHandler(
    repository: MemberRepository,
) {
    private val searcher = MembersSearcher(repository)

    suspend fun handle(query: SearchMembersQuery): List<Member> {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        return searcher(investigationId)
    }
}
