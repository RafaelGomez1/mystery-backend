package mystery.game.backend.investigation.events.application.promotedelayed

import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner

class PromoteDueDelayedEventsCommandHandler(
    delayedEvents: DelayedEventRepository,
    repository: InvestigationEventRepository,
    investigations: InvestigationRepository,
    allocator: SequenceNumberAllocator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactions: TransactionRunner,
    phone: ReceivePhoneEntryCommandHandler,
) {
    private val promoter =
        DueDelayedEventsPromoter(delayedEvents, repository, investigations, allocator, idGenerator, clock, transactions, phone)

    suspend fun handle(command: PromoteDueDelayedEventsCommand) {
        val investigationId =
            InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        promoter(investigationId, PageSize.createOrElse(PageSize.MAX) { InvalidPageSize(PageSize.MAX) })
    }
}
