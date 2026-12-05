package mystery.game.backend.investigation.members.application.remove

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class RemoveMemberCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    transactionRunner: TransactionRunner,
    recordEvents: RecordInvestigationEventsCommandHandler,
) {
    private val remover = MemberRemover(members, investigations, transactionRunner, recordEvents)

    suspend fun handle(command: RemoveMemberCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val memberId = MemberId.createOrElse(command.memberId) { InvalidMemberId(command.memberId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        remover(investigationId, memberId, userId)
    }
}
