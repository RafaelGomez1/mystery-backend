package mystery.game.backend.investigation.members.infrastructure.rest

import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.infrastructure.contract.MemberRole as ApiMemberRole

class MemberResponseMapper {
    fun toResponse(member: Member): MemberResponse =
        when (val role = member.role) {
            is MemberRole.Lead -> response(member, ApiMemberRole.LEAD, name = null)
            is MemberRole.Display -> response(member, ApiMemberRole.DISPLAY, name = null)
            is MemberRole.Detective -> response(member, ApiMemberRole.DETECTIVE, name = role.name.value)
        }

    private fun response(
        member: Member,
        role: ApiMemberRole,
        name: String?,
    ): MemberResponse =
        MemberResponse(
            id = member.id.value,
            investigationId = member.investigationId.value,
            role = role,
            registeredAt = member.registeredAt,
            name = name,
        )
}
