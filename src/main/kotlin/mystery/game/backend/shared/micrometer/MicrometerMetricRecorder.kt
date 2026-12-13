package mystery.game.backend.shared.micrometer

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Tag
import mystery.game.backend.shared.metric.CounterMetric
import mystery.game.backend.shared.metric.Metric
import mystery.game.backend.shared.metric.MetricRecorder

class MicrometerMetricRecorder(
    private val registry: MeterRegistry,
) : MetricRecorder {
    override fun record(metric: Metric) {
        when (metric) {
            is CounterMetric ->
                Counter
                    .builder(metric.name)
                    .description(metric.description)
                    .tags(metric.tags.map { (key, value) -> Tag.of(key, value) })
                    .register(registry)
                    .increment()
        }
    }
}
