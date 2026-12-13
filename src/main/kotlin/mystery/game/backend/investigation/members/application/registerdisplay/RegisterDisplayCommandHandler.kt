package mystery.game.backend.investigation.members.application.registerdisplay

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class RegisterDisplayCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    tokenGenerator: MemberTokenGenerator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactionRunner: TransactionRunner,
    recordEvents: RecordInvestigationEventsCommandHandler,
    caseRules: CaseRules,
    observability: InvestigationObservability,
) {
    private val registrar = DisplayRegistrar(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents, caseRules, observability)

    suspend fun handle(command: RegisterDisplayCommand): MemberRegistration.Created {
        val displayCode = DisplayCode.createOrElse(command.displayCode) { InvestigationNotJoinable("display code") }
        return registrar(displayCode)
    }
}
