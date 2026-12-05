package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SolveInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead accuses the wrong then the right character and finishes while the stream stays open`() {
        val userId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(userId)
        val investigation = startInvestigation(owner, userId)
        val investigationId = idOf(investigation)
        val firstStage = JsonPath.read<String>(investigation, "$.progress.stage")
        val leadCookie = registerLead(owner, investigationId)
        reachLastStage(owner, investigationId, firstStage)

        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val stream = openRecordingStream(client, investigationId, leadCookie, lastEventId = LAST_STAGE_EVENT, received)

        accuse(owner, investigationId, WRONG_CHARACTER)
        val failed = awaitEvent(received, "accusation.failed")
        accuse(owner, investigationId, RIGHT_CHARACTER)
        val succeeded = awaitEvent(received, "accusation.succeeded")

        assertFalse(stream.isDone, "the stream must stay open after accusation.succeeded")
        assertTrue(failed.id()!!.toLong() < succeeded.id()!!.toLong())
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-accusation-failed-event.json",
                "investigationId" to investigationId,
                "characterId" to WRONG_CHARACTER,
            ),
            failed.data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-accusation-succeeded-event.json",
                "investigationId" to investigationId,
                "characterId" to RIGHT_CHARACTER,
            ),
            succeeded.data(),
            JSONCompareMode.LENIENT,
        )

        finishInvestigation(owner, investigationId)

        val types = stream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        assertEquals("investigation.ended", types.last())
        assertEquals(
            listOf("accusation.failed", "accusation.succeeded", "investigation.ended"),
            types.filter { it.startsWith("accusation.") || it == "investigation.ended" },
        )
    }

    private fun reachLastStage(
        owner: WebTestClient,
        investigationId: String,
        stage: String,
    ) {
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/reveal").exchange().expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/unlock").exchange().expectStatus().isNoContent
    }

    private fun accuse(
        owner: WebTestClient,
        investigationId: String,
        characterId: String,
    ) {
        owner.post().uri("/v1/api/investigations/$investigationId/solve")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("investigation/requests/solve-investigation.json", "characterId" to characterId))
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty
    }

    private fun openRecordingStream(
        client: WebTestClient,
        investigationId: String,
        cookieValue: String,
        lastEventId: Long,
        received: MutableList<ServerSentEvent<String>>,
    ): CompletableFuture<List<ServerSentEvent<String>>?> =
        client.get().uri("/v1/api/investigations/$investigationId/events")
            .accept(MediaType.TEXT_EVENT_STREAM)
            .header("Last-Event-ID", lastEventId.toString())
            .cookie("part-$investigationId", cookieValue)
            .exchange()
            .expectStatus().isOk
            .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
            .responseBody
            .filter { it.data() != null }
            .doOnNext { received.add(it) }
            .collectList()
            .toFuture()

    private fun awaitEvent(
        received: List<ServerSentEvent<String>>,
        type: String,
    ): ServerSentEvent<String> {
        val deadline = System.nanoTime() + TIMEOUT.toNanos()
        while (System.nanoTime() < deadline) {
            received.firstOrNull { it.event() == type }?.let { return it }
            Thread.sleep(POLL_MILLIS)
        }
        error("No $type event received within $TIMEOUT")
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
        const val POLL_MILLIS = 50L
        const val LAST_STAGE_EVENT = 4L
        const val WRONG_CHARACTER = "c2"
        const val RIGHT_CHARACTER = "c1"
    }
}
