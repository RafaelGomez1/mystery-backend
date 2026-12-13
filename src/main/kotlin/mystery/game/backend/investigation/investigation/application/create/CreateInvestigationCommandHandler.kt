package mystery.game.backend.investigation.investigation.application.create

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class CreateInvestigationCommandHandler(
    repository: InvestigationRepository,
    codeGenerator: CodeGenerator,
    idGenerator: IdGenerator,
    caseRules: CaseRules,
    clock: Clock,
    transactions: TransactionRunner,
    openPhone: OpenPhoneCommandHandler,
    openBoard: OpenBoardCommandHandler,
    observability: InvestigationObservability,
) {
    private val creator = InvestigationCreator(repository, codeGenerator, idGenerator, caseRules, clock, transactions, openPhone, openBoard, observability)

    suspend fun handle(command: CreateInvestigationCommand): CreateInvestigationResult {
        val caseId = CaseId.createOrElse(command.caseId) { InvalidCaseId(command.caseId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        return creator(caseId, userId)
    }
}
