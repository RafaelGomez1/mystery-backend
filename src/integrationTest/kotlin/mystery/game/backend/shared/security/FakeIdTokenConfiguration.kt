package mystery.game.backend.shared.security

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration
class FakeIdTokenConfiguration {
    @Bean
    fun fakeIdTokenDecoder() = FakeIdTokenDecoder()

    @Bean
    @Primary
    fun idTokenProfileExtractorOverFake(fake: FakeIdTokenDecoder) = IdTokenProfileExtractor(fake.asDecoder())
}
