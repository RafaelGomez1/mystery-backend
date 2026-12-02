package mystery.game.backend.investigation.investigation.application.revealsolution

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageSolutionRevealed
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class SolutionRevealer(
    private val repository: InvestigationRepository,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        stage: StageId,
        ownerId: UserId,
    ) {
        transactions.inTransaction {
            val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
            val revealed = investigation.revealSolution(stage, clock.now())
            if (revealed != investigation) {
                repository.save(revealed)
                recordEvents.handle(
                    listOf(RecordStageSolutionRevealed(id.value.toString(), stage.value)),
                    ownerId.value.toString(),
                )
            }
        }
    }
}
