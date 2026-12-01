package mystery.game.backend.investigation.events.infrastructure.rest.stream

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import org.junit.jupiter.api.Test
import org.springframework.http.codec.ServerSentEvent
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SseHeartbeatTest {
    @Test
    fun `a heartbeat comment is sent on connect and then every interval while the events are quiet`() =
        runTest {
            val beats = mutableListOf<StreamedInvestigationEventSse>()
            val quiet = flow<StreamedInvestigationEventSse> { awaitCancellation() }
            backgroundScope.launch { SseHeartbeat(20.seconds).around(quiet).toList(beats) }

            runCurrent()
            beats.size shouldBe 1

            advanceTimeBy(19.seconds)
            runCurrent()
            beats.size shouldBe 1

            advanceTimeBy(1.seconds)
            runCurrent()
            beats.size shouldBe 2

            advanceTimeBy(20.seconds)
            runCurrent()
            beats.size shouldBe 3
            beats.forEach {
                it.comment() shouldBe "heartbeat"
                it.data() shouldBe null
                it.id() shouldBe null
                it.event() shouldBe null
            }
        }

    @Test
    fun `the stream ends when the events end instead of heartbeating forever`() =
        runTest {
            val event = ServerSentEvent.builder<StreamedInvestigationEvent>().id("7").build()

            val received = withTimeout(5.minutes) { SseHeartbeat(20.seconds).around(flowOf(event)).toList() }

            received.mapNotNull { it.id() } shouldBe listOf("7")
        }
}
