package mystery.game.backend.shared.config

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Configuration
class SharedDependencies {
    @Bean
    fun clock(): Clock = UtcSystemClock()

    @Bean
    fun idGenerator(): IdGenerator = RandomUuidGenerator()
}

private class UtcSystemClock : Clock {
    override fun now(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)
}

private class RandomUuidGenerator : IdGenerator {
    override fun generateId(): UUID = UUID.randomUUID()
}
