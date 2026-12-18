package mystery.game.backend.investigation.events

import mystery.game.backend.investigation.members.Seat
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
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StartAccusationE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead starts the accusation on the last stage, only the display is told, the state shows it and a wrong accusation is listed`() {
        val userId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(userId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, userId)
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val firstStage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))
        reachLastStage(owner, investigationId, firstStage)

        val displayReceived = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val displayStream = openRecordingStream(investigationId, displayCookie, Seat.DISPLAY, displayReceived)
        val leadReceived = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val leadStream = openRecordingStream(investigationId, leadCookie, Seat.LEAD, leadReceived)

        owner.post().uri("/v1/api/investigations/$investigationId/accusation/start").exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val started = awaitEvent(displayReceived, "accusation.started")
        JSONAssert.assertEquals(
            FileLoaderForTest.load("events/responses/streamed-accusation-started-event.json", "investigationId" to investigationId),
            started.data(),
            JSONCompareMode.LENIENT,
        )

        val displayState = readState(investigationId, displayCookie, Seat.DISPLAY)
        val leadState = readState(investigationId, leadCookie, Seat.LEAD)
        val startedAt = OffsetDateTime.parse(JsonPath.read<String>(displayState, "$.accusationStartedAt"))
        val startedFile = FileLoaderForTest.load("investigation/responses/investigation-state-accusation-started.json", "investigationId" to investigationId, "caseId" to caseId)
        JSONAssert.assertEquals(startedFile, displayState, JSONCompareMode.LENIENT)
        JSONAssert.assertEquals(startedFile, leadState, JSONCompareMode.LENIENT)
        assertEquals(startedAt, OffsetDateTime.parse(JsonPath.read<String>(leadState, "$.accusationStartedAt")))

        accuse(owner, investigationId, WRONG_CHARACTER)
        awaitEvent(leadReceived, "accusation.failed")

        val failedFile =
            FileLoaderForTest.load(
                "investigation/responses/investigation-state-accusation-failed.json",
                "investigationId" to investigationId,
                "caseId" to caseId,
                "characterId" to WRONG_CHARACTER,
            )
        val displayAfterFailure = readState(investigationId, displayCookie, Seat.DISPLAY)
        val leadAfterFailure = readState(investigationId, leadCookie, Seat.LEAD)
        JSONAssert.assertEquals(failedFile, displayAfterFailure, JSONCompareMode.LENIENT)
        JSONAssert.assertEquals(failedFile, leadAfterFailure, JSONCompareMode.LENIENT)
        assertEquals(startedAt, OffsetDateTime.parse(JsonPath.read<String>(leadAfterFailure, "$.accusationStartedAt")))

        accuse(owner, investigationId, RIGHT_CHARACTER)

        val displayTypes = displayStream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        val leadTypes = leadStream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        assertEquals(
            listOf("accusation.started", "accusation.failed", "accusation.succeeded", "investigation.ended"),
            displayTypes.filter { it.startsWith("accusation.") || it == "investigation.ended" },
        )
        assertEquals(
            listOf("accusation.failed", "accusation.succeeded", "investigation.ended"),
            leadTypes.filter { it.startsWith("accusation.") || it == "investigation.ended" },
        )
        assertTrue("accusation.started" !in leadTypes)
    }

    private fun readState(
        investigationId: String,
        cookieValue: String,
        seat: Seat,
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId?seat=${seat.role}")
            .cookie(seat.cookieName(investigationId), cookieValue)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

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
        investigationId: String,
        cookieValue: String,
        seat: Seat,
        received: MutableList<ServerSentEvent<String>>,
    ): CompletableFuture<List<ServerSentEvent<String>>?> =
        client.get().uri("/v1/api/investigations/$investigationId/events?seat=${seat.role}")
            .accept(MediaType.TEXT_EVENT_STREAM)
            .header("Last-Event-ID", LAST_STAGE_EVENT_WITH_DISPLAY.toString())
            .cookie(seat.cookieName(investigationId), cookieValue)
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
        const val LAST_STAGE_EVENT_WITH_DISPLAY = 5L
        const val WRONG_CHARACTER = "c2"
        const val RIGHT_CHARACTER = "c1"
    }
}
