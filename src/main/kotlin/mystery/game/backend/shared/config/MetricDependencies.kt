package mystery.game.backend.shared.config

import io.micrometer.core.instrument.MeterRegistry
import mystery.game.backend.shared.metric.MetricRecorder
import mystery.game.backend.shared.micrometer.MicrometerMetricRecorder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MetricDependencies {
    @Bean
    fun metricRecorder(registry: MeterRegistry): MetricRecorder = MicrometerMetricRecorder(registry)
}
