package mystery.game.backend.investigation.investigation.application.abandon

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class AbandonInvestigationCommandHandler(
    repository: InvestigationRepository,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
    observability: InvestigationObservability,
) {
    private val abandoner = InvestigationAbandoner(repository, recordEvents, clock, transactions, observability)

    suspend fun handle(command: AbandonInvestigationCommand) {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        abandoner(id, userId)
    }
}
