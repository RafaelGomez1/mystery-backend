package mystery.game.backend.investigation.investigation.application.startaccusation

import mystery.game.backend.investigation.events.application.record.RecordAccusationStarted
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class AccusationStarter(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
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
            val outline = caseRules.outline(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
            val started = investigation.startAccusation(outline, clock.now())
            if (started !== investigation) {
                repository.save(started)
                recordEvents.handle(listOf(RecordAccusationStarted(id.value.toString())), ownerId.value.toString())
            }
        }
    }
}
