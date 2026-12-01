package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.infrastructure.contract.StreamedInvestigationEvent
import org.springframework.http.codec.ServerSentEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class SseHeartbeat(private val interval: Duration = 20.seconds) {
    fun beats(): Flow<StreamedInvestigationEventSse> =
        flow {
            while (true) {
                emit(ServerSentEvent.builder<StreamedInvestigationEvent>().comment("heartbeat").build())
                delay(interval)
            }
        }
}
