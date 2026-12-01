package mystery.game.backend.investigation.events

import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class StreamInvestigationEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `a display replays what it missed and then receives new events as they are recorded`() {
        val investigationId = UUID.randomUUID().toString()
        val missedStage = "stage-${UUID.randomUUID()}"
        val liveStage = "stage-${UUID.randomUUID()}"
        record(investigationId, missedStage)

        val replayedSeen = CompletableFuture<Unit>()
        val received =
            client.get().uri("/v1/api/investigations/$investigationId/events?role=DISPLAY&lastEventId=0")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk
                .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
                .responseBody
                .filter { it.data() != null }
                .doOnNext { replayedSeen.complete(Unit) }
                .take(2)
                .collectList()
                .toFuture()

        replayedSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)
        record(investigationId, liveStage)
        val events = received.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertStreamed(events[0], investigationId, sequence = 1, stage = missedStage, replayed = true)
        assertStreamed(events[1], investigationId, sequence = 2, stage = liveStage, replayed = false)
    }

    private fun record(
        investigationId: String,
        stage: String,
    ) {
        client.post().uri("/v1/api/investigations/$investigationId/events")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("events/requests/record-stage-unlocked.json", "stage" to stage))
            .exchange()
            .expectStatus().isNoContent
    }

    private fun assertStreamed(
        event: ServerSentEvent<String>,
        investigationId: String,
        sequence: Long,
        stage: String,
        replayed: Boolean,
    ) {
        assertEquals(sequence.toString(), event.id())
        assertEquals("stage.unlocked", event.event())
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-stage-unlocked-event.json",
                "investigationId" to investigationId,
                "sequence" to sequence.toString(),
                "stage" to stage,
                "replayed" to replayed.toString(),
            ),
            event.data(),
            JSONCompareMode.LENIENT,
        )
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
