package mystery.game.backend.investigation.investigation.application.solve

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class SolveInvestigationCommandHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
    observability: InvestigationObservability,
) {
    private val solver = InvestigationSolver(repository, caseRules, recordEvents, clock, transactions, observability)

    suspend fun handle(command: SolveInvestigationCommand) {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val character = CharacterId.createOrElse(command.characterId) { InvalidCharacterId(command.characterId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        solver(id, character, userId)
    }
}
