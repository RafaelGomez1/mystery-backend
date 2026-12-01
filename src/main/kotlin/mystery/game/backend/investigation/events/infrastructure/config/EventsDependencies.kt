package mystery.game.backend.investigation.events.infrastructure.config

import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.infrastructure.persistence.JpaInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.persistence.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.persistence.MongoSequenceNumberAllocator
import mystery.game.backend.shared.clock.Clock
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
    fun sequenceNumberAllocator(template: ReactiveMongoTemplate): SequenceNumberAllocator =
        MongoSequenceNumberAllocator(template)

    @Bean
    fun recordInvestigationEventsCommandHandler(
        repository: InvestigationEventRepository,
        allocator: SequenceNumberAllocator,
        clock: Clock,
        transactions: TransactionRunner,
    ): RecordInvestigationEventsCommandHandler =
        RecordInvestigationEventsCommandHandler(repository, allocator, clock, transactions)

    @Bean
    fun searchInvestigationEventsQueryHandler(
        repository: InvestigationEventRepository,
    ): SearchInvestigationEventsQueryHandler = SearchInvestigationEventsQueryHandler(repository)

    @Bean
    fun findLatestSequenceQueryHandler(repository: InvestigationEventRepository): FindLatestSequenceQueryHandler =
        FindLatestSequenceQueryHandler(repository)
}
