package mystery.game.backend.investigation.events.infrastructure.config

import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.infrastructure.database.JpaDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.JpaInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.mongodb.core.ReactiveMongoTemplate

@Configuration
class EventsDependencies {
    @Bean
    fun investigationEventRepository(repository: JpaInvestigationEventRepository): InvestigationEventRepository =
        MongoInvestigationEventRepository(repository)

    @Bean
    fun delayedEventRepository(repository: JpaDelayedEventRepository): DelayedEventRepository =
        MongoDelayedEventRepository(repository)

    @Bean
    fun sequenceNumberAllocator(template: ReactiveMongoTemplate): SequenceNumberAllocator =
        MongoSequenceNumberAllocator(template)

    @Bean
    fun recordInvestigationEventsCommandHandler(
        repository: InvestigationEventRepository,
        delayedEvents: DelayedEventRepository,
        investigations: InvestigationRepository,
        allocator: SequenceNumberAllocator,
        idGenerator: IdGenerator,
        clock: Clock,
        transactions: TransactionRunner,
        phone: ReceivePhoneEntryCommandHandler,
    ): RecordInvestigationEventsCommandHandler =
        RecordInvestigationEventsCommandHandler(
            repository,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            phone,
        )

    @Bean
    fun promoteDueDelayedEventsCommandHandler(
        delayedEvents: DelayedEventRepository,
        repository: InvestigationEventRepository,
        investigations: InvestigationRepository,
        allocator: SequenceNumberAllocator,
        idGenerator: IdGenerator,
        clock: Clock,
        transactions: TransactionRunner,
        phone: ReceivePhoneEntryCommandHandler,
    ): PromoteDueDelayedEventsCommandHandler =
        PromoteDueDelayedEventsCommandHandler(
            delayedEvents,
            repository,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            phone,
        )

    @Bean
    fun searchInvestigationEventsQueryHandler(
        repository: InvestigationEventRepository,
    ): SearchInvestigationEventsQueryHandler = SearchInvestigationEventsQueryHandler(repository)

    @Bean
    fun findLatestSequenceQueryHandler(repository: InvestigationEventRepository): FindLatestSequenceQueryHandler =
        FindLatestSequenceQueryHandler(repository)

    @Bean
    fun searchSeatsQueryHandler(members: MemberRepository): SearchSeatsQueryHandler = SearchSeatsQueryHandler(members)
}
