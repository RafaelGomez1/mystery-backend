package mystery.game.backend.investigation.members.application.remove

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.application.removedEvent
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria.ById
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByInvestigationAndId
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.domain.exception.MemberNotFound
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class MemberRemover(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val transactionRunner: TransactionRunner,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        memberId: MemberId,
        ownerId: UserId,
    ) {
        investigations.find(ByIdAndOwner(investigationId, ownerId)) ?: throw InvestigationNotFound(investigationId)
        val member = members.find(ByInvestigationAndId(investigationId, memberId)) ?: throw MemberNotFound(investigationId, memberId)
        transactionRunner.inTransaction {
            members.delete(ById(member.id))
            recordEvents.handle(listOf(member.removedEvent()), ownerId.value.toString())
        }
    }
}
