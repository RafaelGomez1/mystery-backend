package mystery.game.backend.investigation.members.application.registerlead

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class RegisterLeadCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    tokenGenerator: MemberTokenGenerator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactionRunner: TransactionRunner,
    recordEvents: RecordInvestigationEventsCommandHandler,
) {
    private val registrar = LeadRegistrar(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents)

    suspend fun handle(command: RegisterLeadCommand): MemberRegistration {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        val existingToken =
            command.existingToken?.takeIf { it.isNotBlank() }?.let {
                MemberToken.createOrElse(it) { IllegalStateException("A non-blank token was rejected") }
            }
        return registrar(investigationId, userId, existingToken)
    }
}
