package mystery.game.backend.investigation.members.application.registerlead

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.application.joinedEvent
import mystery.game.backend.investigation.members.application.removedEvent
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByTokenHash
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class LeadRegistrar(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val tokenGenerator: MemberTokenGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactionRunner: TransactionRunner,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        ownerId: UserId,
        existingToken: MemberToken?,
    ): MemberRegistration {
        val investigation =
            investigations.find(ByIdAndOwner(investigationId, ownerId)) ?: throw InvestigationNotFound(investigationId)
        if (!investigation.isReadableAt(clock.now())) throw InvestigationNotActive(investigationId)

        val existing = existingToken?.let { members.find(ByTokenHash(it.hash())) }?.takeIf { it.isLeadOf(investigationId) }
        if (existing != null) return MemberRegistration.Existing(existing)

        val token = tokenGenerator.generate()
        val lead = Member.registerLead(MemberId.from(idGenerator.generateId()), investigationId, token, clock.now())
        transactionRunner.inTransaction {
            val replaced = members.find(FindMemberCriteria.LeadOfInvestigation(investigationId))
            members.delete(DeleteMemberCriteria.LeadOfInvestigation(investigationId))
            members.save(lead)
            recordEvents.handle(listOfNotNull(replaced?.removedEvent(), lead.joinedEvent()), ownerId.value.toString())
        }
        return MemberRegistration.Created(lead, token)
    }
}
