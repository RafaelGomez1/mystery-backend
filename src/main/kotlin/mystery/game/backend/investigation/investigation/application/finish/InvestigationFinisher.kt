package mystery.game.backend.investigation.investigation.application.finish

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEnded
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class InvestigationFinisher(
    private val repository: InvestigationRepository,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ) {
        transactions.inTransaction {
            val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
            val finished = investigation.finish(clock.now())
            if (finished != investigation) {
                repository.save(finished)
                recordEvents.handle(listOf(RecordInvestigationEnded(id.value.toString())), ownerId.value.toString())
            }
        }
    }
}
