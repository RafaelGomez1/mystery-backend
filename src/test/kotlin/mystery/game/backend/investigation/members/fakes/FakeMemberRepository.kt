package mystery.game.backend.investigation.members.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.ExistsMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.MemberTokenHash
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.shared.fakes.FakeRepository

class FakeMemberRepository :
    MemberRepository,
    FakeRepository<MemberId, Member> {
    override val elements = mutableMapOf<MemberId, Member>()
    override val errors = mutableListOf<Throwable>()

    fun assertCount(expected: Int) = elements.size shouldBe expected

    fun assertTokenHash(
        id: MemberId,
        expected: MemberTokenHash,
    ) = elements[id]?.tokenHash shouldBe expected

    override suspend fun save(member: Member) {
        willFailWith { elements.saveOrUpdate(member, member.id) }
    }

    override suspend fun find(criteria: FindMemberCriteria): Member? =
        willFailWith {
            when (criteria) {
                is FindMemberCriteria.ByTokenHash -> elements.values.firstOrNull { it.tokenHash == criteria.tokenHash }
                is FindMemberCriteria.DisplayOfInvestigation ->
                    elements.values.firstOrNull { it.investigationId == criteria.investigationId && it.role is MemberRole.Display }
                is FindMemberCriteria.LeadOfInvestigation ->
                    elements.values.firstOrNull { it.investigationId == criteria.investigationId && it.role is MemberRole.Lead }
                is FindMemberCriteria.ByInvestigationAndId ->
                    elements[criteria.id]?.takeIf { it.investigationId == criteria.investigationId }
            }
        }

    override suspend fun search(criteria: SearchMembersCriteria): List<Member> =
        willFailWith {
            when (criteria) {
                is SearchMembersCriteria.ByInvestigation ->
                    elements.values
                        .filter { it.investigationId == criteria.investigationId }
                        .sortedWith(compareBy<Member> { it.registeredAt }.thenBy { it.id.value.toString() })
            }
        }

    override suspend fun delete(criteria: DeleteMemberCriteria) {
        willFailWith {
            when (criteria) {
                is DeleteMemberCriteria.ById -> elements.remove(criteria.id)
                is DeleteMemberCriteria.DisplayOfInvestigation ->
                    elements.values.removeAll { it.investigationId == criteria.investigationId && it.role is MemberRole.Display }
                is DeleteMemberCriteria.LeadOfInvestigation ->
                    elements.values.removeAll { it.investigationId == criteria.investigationId && it.role is MemberRole.Lead }
            }
        }
    }

    override suspend fun exists(criteria: ExistsMemberCriteria): Boolean =
        willFailWith {
            when (criteria) {
                is ExistsMemberCriteria.DetectiveNameInInvestigation ->
                    elements.values.any {
                        it.investigationId == criteria.investigationId && it.role == MemberRole.Detective(criteria.name)
                    }
            }
        }
}
