package mystery.game.backend.investigation.members.application.registerdisplay

import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner

class RegisterDisplayCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    tokenGenerator: MemberTokenGenerator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactionRunner: TransactionRunner,
) {
    private val registrar = DisplayRegistrar(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner)

    suspend fun handle(command: RegisterDisplayCommand): MemberRegistration.Created {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val displayCode = DisplayCode.createOrElse(command.displayCode) { InvestigationNotJoinable("display code") }
        return registrar(investigationId, displayCode)
    }
}
