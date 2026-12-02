package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class InvestigationEventRecorder(
    private val repository: InvestigationEventRepository,
    private val investigations: InvestigationRepository,
    private val allocator: SequenceNumberAllocator,
    private val clock: Clock,
    private val transactions: TransactionRunner,
) {
    suspend operator fun invoke(
        events: List<EventToRecord>,
        ownerId: UserId,
    ) {
        require(events.isNotEmpty()) { "At least one event is required" }
        events.map { it.investigationId }.distinct().forEach {
            investigations.find(ByIdAndOwner(it, ownerId)) ?: throw InvestigationNotFound(it)
        }
        val now = clock.now()
        transactions.inTransaction {
            events.forEach {
                val sequence = allocator.next(it.investigationId)
                if (repository.exists(ExistsInvestigationEventCriteria.BySequence(it.investigationId, sequence))) {
                    throw EventSequenceAlreadyRecorded(it.investigationId, sequence)
                }
                repository.save(InvestigationEvent.record(it.investigationId, sequence, it.payload, now))
            }
        }
    }
}
