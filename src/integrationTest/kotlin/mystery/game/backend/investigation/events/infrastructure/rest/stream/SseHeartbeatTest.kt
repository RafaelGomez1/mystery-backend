package mystery.game.backend.investigation.events.infrastructure.rest.stream

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SseHeartbeatTest {
    @Test
    fun `a heartbeat comment is sent on connect and then every interval, carrying no event`() =
        runTest {
            val beats = mutableListOf<StreamedInvestigationEventSse>()
            backgroundScope.launch { SseHeartbeat(20.seconds).beats().toList(beats) }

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
}
