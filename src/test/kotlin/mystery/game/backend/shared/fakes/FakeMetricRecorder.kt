package mystery.game.backend.shared.fakes

import mystery.game.backend.shared.metric.Metric
import mystery.game.backend.shared.metric.MetricRecorder
import kotlin.test.assertTrue

class FakeMetricRecorder : MetricRecorder {
    private val recorded = mutableListOf<Recorded>()

    override fun record(metric: Metric) {
        recorded += metric.snapshot()
    }

    fun assertRecorded(expected: Metric) =
        assertTrue(expected.snapshot() in recorded, "Metric ${expected.snapshot()} not recorded; recorded: $recorded")

    fun assertNothingRecorded() = assertTrue(recorded.isEmpty(), "Unexpected metrics: $recorded")

    fun resetFake() = recorded.clear()

    private fun Metric.snapshot() = Recorded(this::class, name, tags)

    private data class Recorded(
        val kind: kotlin.reflect.KClass<out Metric>,
        val name: String,
        val tags: Map<String, String>,
    )
}
