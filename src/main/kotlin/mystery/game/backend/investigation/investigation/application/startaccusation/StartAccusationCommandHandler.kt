package mystery.game.backend.investigation.investigation.application.startaccusation

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class StartAccusationCommandHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
) {
    private val starter = AccusationStarter(repository, caseRules, recordEvents, clock, transactions)

    suspend fun handle(command: StartAccusationCommand) {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        starter(id, userId)
    }
}
