package mystery.game.backend.investigation.investigation.application.abandon

import mystery.game.backend.investigation.events.application.record.RecordInvestigationCanceled
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationFinishedMetric
import mystery.game.backend.investigation.investigation.domain.InvestigationFinishedMetric.Outcome
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.metric.MetricRecorder
import mystery.game.backend.shared.transaction.TransactionRunner

class InvestigationAbandoner(
    private val repository: InvestigationRepository,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val metrics: MetricRecorder,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ) {
        val canceled =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val abandoned = investigation.abandon(clock.now())
                val changed = abandoned != investigation
                if (changed) {
                    repository.save(abandoned)
                    recordEvents.handle(listOf(RecordInvestigationCanceled(id.value.toString())), ownerId.value.toString())
                }
                changed
            }
        if (canceled) metrics.record(InvestigationFinishedMetric(Outcome.ABANDONED))
    }
}
