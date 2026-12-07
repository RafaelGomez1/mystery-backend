package mystery.game.backend.investigation.members.domain

import mystery.game.backend.shared.id.InvestigationId

interface MemberRepository {
    suspend fun save(member: Member)

    suspend fun find(criteria: FindMemberCriteria): Member?

    suspend fun search(criteria: SearchMembersCriteria): List<Member>

    suspend fun delete(criteria: DeleteMemberCriteria)

    suspend fun exists(criteria: ExistsMemberCriteria): Boolean
}

sealed interface FindMemberCriteria {
    data class ByTokenHash(val tokenHash: MemberTokenHash) : FindMemberCriteria

    data class DisplayOfInvestigation(val investigationId: InvestigationId) : FindMemberCriteria

    data class LeadOfInvestigation(val investigationId: InvestigationId) : FindMemberCriteria

    data class ByInvestigationAndId(val investigationId: InvestigationId, val id: MemberId) : FindMemberCriteria
}

sealed interface SearchMembersCriteria {
    data class ByInvestigation(val investigationId: InvestigationId) : SearchMembersCriteria
}

sealed interface DeleteMemberCriteria {
    data class ById(val id: MemberId) : DeleteMemberCriteria

    data class DisplayOfInvestigation(val investigationId: InvestigationId) : DeleteMemberCriteria

    data class LeadOfInvestigation(val investigationId: InvestigationId) : DeleteMemberCriteria
}

sealed interface ExistsMemberCriteria {
    data class DetectiveNameInInvestigation(val investigationId: InvestigationId, val name: DetectiveName) : ExistsMemberCriteria
}
