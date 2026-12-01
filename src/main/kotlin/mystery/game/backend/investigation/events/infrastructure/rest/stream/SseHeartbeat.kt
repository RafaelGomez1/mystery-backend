package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import org.springframework.http.codec.ServerSentEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class SseHeartbeat(private val interval: Duration = 20.seconds) {
    fun around(events: Flow<StreamedInvestigationEventSse>): Flow<StreamedInvestigationEventSse> =
        channelFlow {
            val beats = launch { beat() }
            events.collect { send(it) }
            beats.cancel()
        }

    private suspend fun ProducerScope<StreamedInvestigationEventSse>.beat() {
        while (true) {
            send(ServerSentEvent.builder<StreamedInvestigationEvent>().comment("heartbeat").build())
            delay(interval)
        }
    }
}
