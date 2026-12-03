package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventId
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEntryNumber
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryResult
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class InvestigationEventRecorder(
    private val repository: InvestigationEventRepository,
    private val delayedEvents: DelayedEventRepository,
    private val investigations: InvestigationRepository,
    private val allocator: SequenceNumberAllocator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val addPhoneEntryCommandHandler: ReceivePhoneEntryCommandHandler,
) {
    private val phoneCommands = PhoneEntryCommandMapper()

    suspend operator fun invoke(
        events: List<EventToRecord>,
        ownerId: UserId,
    ) {
        require(events.isNotEmpty()) { "At least one event is required" }
        events.map { it.investigationId }.distinct().forEach {
            investigations.find(ByIdAndOwner(it, ownerId)) ?: throw InvestigationNotFound(it)
        }
        val now = clock.now()
        val (immediate, delayed) = events.partition { it.delay.isImmediate() }
        transactions.inTransaction {
            // One millisecond per event keeps the authoring order of events that share a delay, because rows are promoted by visibleAt.
            delayed.forEachIndexed { index, event ->
                delayedEvents.save(
                    DelayedEvent.schedule(
                        DelayedEventId.from(idGenerator.generateId()),
                        event.investigationId,
                        ownerId,
                        event.payload,
                        event.delay,
                        now.plusNanos(index * NANOS_PER_MILLI),
                    ),
                )
            }
            immediate.forEach {
                val payload = announcement(it) ?: return@forEach
                val sequence = allocator.next(it.investigationId)
                if (repository.exists(ExistsInvestigationEventCriteria.BySequence(it.investigationId, sequence))) {
                    throw EventSequenceAlreadyRecorded(it.investigationId, sequence)
                }
                repository.save(InvestigationEvent.record(it.investigationId, sequence, payload, now))
            }
        }
    }

    private suspend fun announcement(event: EventToRecord): InvestigationEventPayload? =
        when (val content = event.payload) {
            is EventContent.Notice -> content.payload
            is EventContent.PhoneMessage ->
                addPhoneEntryCommandHandler.handle(phoneCommands.toCommand(event.investigationId, content)).announce { number ->
                    PhoneMessageReceived(content.phoneEventId, number)
                }
            is EventContent.PhoneCall ->
                addPhoneEntryCommandHandler.handle(phoneCommands.toCommand(event.investigationId, content)).announce { number ->
                    PhoneCallReceived(content.phoneEventId, number)
                }
        }

    private fun ReceivePhoneEntryResult.announce(payload: (PhoneEntryNumber) -> InvestigationEventPayload): InvestigationEventPayload? =
        when (this) {
            is ReceivePhoneEntryResult.Received ->
                payload(PhoneEntryNumber.createOrElse(entryNumber) { IllegalStateException("The phone returned the entry number $entryNumber") })
            is ReceivePhoneEntryResult.AlreadyReceived -> null
        }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
