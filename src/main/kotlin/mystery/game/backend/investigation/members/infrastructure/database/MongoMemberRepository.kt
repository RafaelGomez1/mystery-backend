package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.flow.toList
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.ExistsMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria

class MongoMemberRepository(
    private val repository: JpaMemberRepository,
) : MemberRepository {
    override suspend fun save(member: Member) {
        repository.save(member.toDocument())
    }

    override suspend fun find(criteria: FindMemberCriteria): Member? =
        when (criteria) {
            is FindMemberCriteria.ByTokenHash -> repository.findByTokenHash(criteria.tokenHash.value)
            is FindMemberCriteria.DisplayOfInvestigation -> repository.findByDisplayKey(displayKeyOf(criteria.investigationId))
            is FindMemberCriteria.LeadOfInvestigation -> repository.findByLeadKey(leadKeyOf(criteria.investigationId))
            is FindMemberCriteria.ByInvestigationAndId ->
                repository.findByIdAndInvestigationId(criteria.id.value.toString(), criteria.investigationId.value.toString())
        }?.toDomain()

    override suspend fun search(criteria: SearchMembersCriteria): List<Member> =
        when (criteria) {
            is SearchMembersCriteria.ByInvestigation ->
                repository.findAllByInvestigationIdOrderByRegisteredAtAscIdAsc(criteria.investigationId.value.toString()).toList()
        }.map { it.toDomain() }

    override suspend fun delete(criteria: DeleteMemberCriteria) {
        when (criteria) {
            is DeleteMemberCriteria.ById -> repository.deleteById(criteria.id.value.toString())
            is DeleteMemberCriteria.DisplayOfInvestigation -> repository.deleteByDisplayKey(displayKeyOf(criteria.investigationId))
            is DeleteMemberCriteria.LeadOfInvestigation -> repository.deleteByLeadKey(leadKeyOf(criteria.investigationId))
        }
    }

    override suspend fun exists(criteria: ExistsMemberCriteria): Boolean =
        when (criteria) {
            is ExistsMemberCriteria.DetectiveNameInInvestigation ->
                repository.existsByDetectiveKey(detectiveKeyOf(criteria.investigationId, criteria.name))
        }
}
