package mystery.game.backend.shared.security

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration
class FakeAdminTokenConfiguration {
    @Bean
    fun fakeAdminTokenDecoder() = FakeAdminTokenDecoder()

    @Bean
    @Primary
    fun adminAccessTokenDecoderOverFake(fake: FakeAdminTokenDecoder) = AdminAccessTokenDecoder(fake.asDecoder())
}
