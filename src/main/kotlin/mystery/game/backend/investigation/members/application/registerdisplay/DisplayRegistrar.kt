package mystery.game.backend.investigation.members.application.registerdisplay

import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ActiveByDisplayCode
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria.DisplayOfInvestigation
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner

class DisplayRegistrar(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val tokenGenerator: MemberTokenGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactionRunner: TransactionRunner,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        displayCode: DisplayCode,
    ): MemberRegistration.Created {
        val investigation =
            investigations.find(ActiveByDisplayCode(displayCode))?.takeIf { it.id == investigationId }
                ?: throw InvestigationNotJoinable("display code")
        val token = tokenGenerator.generate()
        val display = Member.registerDisplay(MemberId.from(idGenerator.generateId()), investigation.id, token, clock.now())
        transactionRunner.inTransaction {
            members.delete(DisplayOfInvestigation(investigation.id))
            members.save(display)
        }
        return MemberRegistration.Created(display, token)
    }
}
