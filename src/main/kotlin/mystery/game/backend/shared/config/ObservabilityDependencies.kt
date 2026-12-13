package mystery.game.backend.shared.config

import io.micrometer.core.instrument.MeterRegistry
import mystery.game.backend.shared.observability.CaseObservability
import mystery.game.backend.shared.observability.InvestigationObservability
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ObservabilityDependencies {
    @Bean
    fun caseObservability(registry: MeterRegistry): CaseObservability = CaseObservability(registry)

    @Bean
    fun investigationObservability(registry: MeterRegistry): InvestigationObservability = InvestigationObservability(registry)
}
