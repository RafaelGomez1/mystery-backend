package mystery.game.backend.investigation.investigation.application.finishintro

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class FinishIntroCommandHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
    observability: InvestigationObservability,
) {
    private val finisher = IntroFinisher(repository, caseRules, recordEvents, clock, transactions, observability)

    suspend fun handle(command: FinishIntroCommand) {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val ownerId = UserId.createOrElse(command.ownerId) { InvalidUserId(command.ownerId) }
        finisher(id, ownerId)
    }
}
