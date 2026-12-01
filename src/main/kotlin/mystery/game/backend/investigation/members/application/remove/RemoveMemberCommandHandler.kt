package mystery.game.backend.investigation.members.application.remove

import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.shared.id.InvestigationId

class RemoveMemberCommandHandler(
    repository: MemberRepository,
) {
    private val remover = MemberRemover(repository)

    suspend fun handle(command: RemoveMemberCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val memberId = MemberId.createOrElse(command.memberId) { InvalidMemberId(command.memberId) }
        remover(investigationId, memberId)
    }
}
