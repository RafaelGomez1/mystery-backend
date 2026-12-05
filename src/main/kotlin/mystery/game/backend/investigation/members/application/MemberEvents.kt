package mystery.game.backend.investigation.members.application

import mystery.game.backend.investigation.events.application.record.MemberRoleToRecord
import mystery.game.backend.investigation.events.application.record.RecordMemberJoined
import mystery.game.backend.investigation.events.application.record.RecordMemberRemoved
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRole

fun Member.joinedEvent(): RecordMemberJoined =
    RecordMemberJoined(
        investigationId = investigationId.value.toString(),
        memberId = id.value.toString(),
        role =
            when (val memberRole = role) {
                is MemberRole.Lead -> MemberRoleToRecord.Lead
                is MemberRole.Display -> MemberRoleToRecord.Display
                is MemberRole.Detective -> MemberRoleToRecord.Detective(memberRole.name.value)
            },
    )

fun Member.removedEvent(): RecordMemberRemoved =
    RecordMemberRemoved(investigationId = investigationId.value.toString(), memberId = id.value.toString())
