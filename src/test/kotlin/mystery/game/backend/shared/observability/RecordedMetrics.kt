package mystery.game.backend.shared.observability

import io.micrometer.core.instrument.Tag
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecordedMetrics {
    private val registry = SimpleMeterRegistry()

    val cases = CaseObservability(registry)

    val investigations = InvestigationObservability(registry)

    fun assertRecorded(
        metric: String,
        vararg tags: Pair<String, String>,
    ) {
        val expected = tags.map { (key, value) -> Tag.of(key, value) }.toSet()
        val recorded = registry.find(metric).counters().map { it.id.tags.toSet() to it.count() }
        assertEquals(listOf(expected to 1.0), recorded, "Expected $metric to be recorded once with $expected")
    }

    fun assertNotRecorded(metric: String) {
        assertTrue(registry.find(metric).meters().isEmpty(), "Expected $metric not to be recorded")
    }

    fun assertNothingRecorded() {
        assertTrue(registry.meters.isEmpty(), "Expected no metric, got ${registry.meters.map { it.id }}")
    }

    fun reset() {
        registry.clear()
    }
}
