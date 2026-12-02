package mystery.game.backend.shared.config

import mystery.game.backend.shared.rest.CurrentExchangeFilter
import mystery.game.backend.shared.rest.PartCookieFilter
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class WebExchangeDependencies {
    @Bean
    fun currentExchangeFilter(): CurrentExchangeFilter = CurrentExchangeFilter()

    @Bean
    fun partCookieFilter(
        @Value("\${mystery.security.cookie-secure:true}") secure: Boolean,
    ): PartCookieFilter = PartCookieFilter(secure)
}
