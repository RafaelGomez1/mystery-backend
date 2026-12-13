package mystery.game.backend.investigation.members.application.registerdisplay

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ActiveByDisplayCode
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.application.joinedEvent
import mystery.game.backend.investigation.members.application.removedEvent
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class DisplayRegistrar(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val tokenGenerator: MemberTokenGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactionRunner: TransactionRunner,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val caseRules: CaseRules,
    private val observability: InvestigationObservability,
) {
    suspend operator fun invoke(displayCode: DisplayCode): MemberRegistration.Created {
        val investigation = investigations.find(ActiveByDisplayCode(displayCode)) ?: throw InvestigationNotJoinable("display code")
        val caseReference = caseRules.caseReference(investigation.caseId, investigation.userId) ?: throw InvestigationNotJoinable("display code")
        val token = tokenGenerator.generate()
        val display = Member.registerDisplay(MemberId.from(idGenerator.generateId()), investigation.id, token, clock.now())
        transactionRunner.inTransaction {
            val replaced = members.find(FindMemberCriteria.DisplayOfInvestigation(investigation.id))
            members.delete(DeleteMemberCriteria.DisplayOfInvestigation(investigation.id))
            members.save(display)
            recordEvents.handle(listOfNotNull(replaced?.removedEvent(), display.joinedEvent()), investigation.userId.value.toString())
        }
        observability.recordDisplayJoined(investigation.id, caseReference)
        return MemberRegistration.Created(display, token)
    }
}
