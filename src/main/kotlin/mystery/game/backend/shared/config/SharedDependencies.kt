package mystery.game.backend.shared.config

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.persistence.MongoTransactionRunner
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.mongodb.ReactiveMongoDatabaseFactory
import org.springframework.data.mongodb.ReactiveMongoTransactionManager
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Configuration
class SharedDependencies {
    @Bean
    fun clock(): Clock = UtcSystemClock()

    @Bean
    fun idGenerator(): IdGenerator = RandomUuidGenerator()

    @Bean
    fun reactiveMongoTransactionManager(factory: ReactiveMongoDatabaseFactory): ReactiveMongoTransactionManager =
        ReactiveMongoTransactionManager(factory)

    @Bean
    fun transactionRunner(manager: ReactiveMongoTransactionManager): TransactionRunner = MongoTransactionRunner(manager)
}

private class UtcSystemClock : Clock {
    override fun now(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)
}

private class RandomUuidGenerator : IdGenerator {
    override fun generateId(): UUID = UUID.randomUUID()
}
