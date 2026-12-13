package mystery.game.backend.investigation.members.application.registerdetective

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.NameGenerator
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class RegisterDetectiveCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    signer: InviteCodeSigner,
    nameGenerator: NameGenerator,
    tokenGenerator: MemberTokenGenerator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactionRunner: TransactionRunner,
    recordEvents: RecordInvestigationEventsCommandHandler,
    caseRules: CaseRules,
    observability: InvestigationObservability,
) {
    private val registrar = DetectiveRegistrar(members, investigations, signer, nameGenerator, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents, caseRules, observability)

    suspend fun handle(command: RegisterDetectiveCommand): MemberRegistration.Created {
        val inviteCode = InviteCode.createOrElse(command.inviteCode) { InvestigationNotJoinable("invite code") }
        return registrar(inviteCode)
    }
}
