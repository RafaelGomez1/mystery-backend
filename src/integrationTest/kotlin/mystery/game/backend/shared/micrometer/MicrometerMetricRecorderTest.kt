package mystery.game.backend.shared.micrometer

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import mystery.game.backend.cases.cases.domain.CasePurchasedMetric
import mystery.game.backend.investigation.investigation.domain.InvestigationStartedMetric
import mystery.game.backend.shared.mother.GenreMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MicrometerMetricRecorderTest {
    private val registry = SimpleMeterRegistry()
    private val recorder = MicrometerMetricRecorder(registry)

    @Test
    fun `recording a counter metric twice counts two on one counter with its name, description and tags`() {
        recorder.record(CasePurchasedMetric(GenreMother.of("MURDER")))
        recorder.record(CasePurchasedMetric(GenreMother.of("MURDER")))

        val counter = assertNotNull(registry.find("mystery.cases.purchased").tags("genre", "murder").counter())
        assertEquals(2.0, counter.count())
        assertEquals("Copies of a catalogue case purchased", counter.id.description)
        assertEquals(1, registry.find("mystery.cases.purchased").counters().size)
    }

    @Test
    fun `the same metric with different tag values is counted as separate series`() {
        recorder.record(CasePurchasedMetric(GenreMother.of("MURDER")))
        recorder.record(CasePurchasedMetric(GenreMother.of("THEFT")))

        assertEquals(1.0, registry.find("mystery.cases.purchased").tags("genre", "murder").counter()?.count())
        assertEquals(1.0, registry.find("mystery.cases.purchased").tags("genre", "theft").counter()?.count())
    }

    @Test
    fun `a counter metric without tags is counted with no tags`() {
        recorder.record(InvestigationStartedMetric())

        val counter = assertNotNull(registry.find("mystery.investigations.started").counter())
        assertEquals(1.0, counter.count())
        assertEquals(emptyList(), counter.id.tags)
    }
}
