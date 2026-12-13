package mystery.game.backend.shared.observability

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Tag

abstract class MetricRecorder(
    private val registry: MeterRegistry,
) {
    protected fun incrementCounter(
        metric: String,
        vararg tags: Pair<String, String>,
    ) {
        registry.counter(metric, tags.map { (key, value) -> Tag.of(key, value) }).increment()
    }
}
