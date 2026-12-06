package mystery.game.backend.investigation.events.application.promotedelayed

import mystery.game.backend.investigation.events.application.record.EventToRecord
import mystery.game.backend.investigation.events.application.record.InvestigationEventRecorder
import mystery.game.backend.investigation.events.domain.DeleteDelayedEventCriteria
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner

class DueDelayedEventsPromoter(
    private val delayedEvents: DelayedEventRepository,
    repository: InvestigationEventRepository,
    private val investigations: InvestigationRepository,
    allocator: SequenceNumberAllocator,
    idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    phone: ReceivePhoneEntryCommandHandler,
) {
    private val eventRecorder =
        InvestigationEventRecorder(repository, delayedEvents, investigations, allocator, idGenerator, clock, transactions, phone)

    suspend operator fun invoke(
        investigationId: InvestigationId,
        limit: PageSize,
    ) {
        val now = clock.now()
        if (delayedEvents.search(SearchDelayedEventsCriteria.DueOf(investigationId, now, limit)).isEmpty()) return
        transactions.inTransaction {
            val due = delayedEvents.search(SearchDelayedEventsCriteria.DueOf(investigationId, now, limit))
            if (due.isNotEmpty()) {
                val active = investigations.find(ById(investigationId))?.isOngoing() == true
                due.forEach { event ->
                    delayedEvents.delete(DeleteDelayedEventCriteria.ById(event.id))
                    if (active) eventRecorder(listOf(EventToRecord(investigationId, event.payload)), event.ownerId)
                }
            }
        }
    }
}
