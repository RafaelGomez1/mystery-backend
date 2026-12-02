package mystery.game.backend.investigation.members.infrastructure.rest.remove

import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommand

class RemoveMemberApiMapper {
    fun toCommand(
        investigationId: String,
        memberId: String,
        userId: String,
    ): RemoveMemberCommand = RemoveMemberCommand(investigationId, memberId, userId)
}
