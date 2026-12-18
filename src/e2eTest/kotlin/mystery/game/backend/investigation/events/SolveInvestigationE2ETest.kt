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
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SolveInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead accuses the wrong then the right character and the investigation finishes and closes the stream`() {
        val userId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(userId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, userId)
        val investigationId = idOf(investigation)
        val firstStage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)
        reachLastStage(owner, investigationId, firstStage)

        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val stream = openRecordingStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = LAST_STAGE_EVENT, received)

        accuse(owner, investigationId, WRONG_CHARACTER)
        val failed = awaitEvent(received, "accusation.failed")
        accuse(owner, investigationId, RIGHT_CHARACTER)
        val succeeded = awaitEvent(received, "accusation.succeeded")

        assertEquals(2, JsonPath.read<Int>(failed.data(), "$.payload.attemptsLeft"))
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

        val types = stream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        assertEquals("investigation.ended", types.last())
        assertEquals(
            listOf("accusation.failed", "accusation.succeeded", "investigation.ended"),
            types.filter { it.startsWith("accusation.") || it == "investigation.ended" },
        )
        assertEquals("FINISHED", JsonPath.read<String>(readState(investigationId, leadCookie, Seat.LEAD), "$.status"))

        val culprit =
            client.get().uri("/v1/api/investigations/$investigationId/culprit?seat=lead")
                .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        assertEquals(RIGHT_CHARACTER, JsonPath.read<String>(culprit, "$.culprit.id"))
    }

    @Test
    fun `the lead uses the three accusation attempts, the investigation finishes and the display still reads the state and the culprit`() {
        val userId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(userId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, userId, "catalogue/requests/create-catalogue-case-with-four-characters.json")
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val firstStage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))
        reachLastStage(owner, investigationId, firstStage)

        val displayReceived = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val displayStream = openRecordingStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = LAST_STAGE_EVENT_WITH_DISPLAY, displayReceived)
        val leadReceived = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val leadStream = openRecordingStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = LAST_STAGE_EVENT_WITH_DISPLAY, leadReceived)

        WRONG_CHARACTERS.forEach { accuse(owner, investigationId, it) }

        val failed = awaitEvents(displayReceived, "accusation.failed", MAX_ATTEMPTS - 1)
        val exhausted = awaitEvents(displayReceived, "accusation.attemptsExhausted", 1).single()
        assertEquals(listOf(2, 1), failed.map { JsonPath.read<Int>(it.data(), "$.payload.attemptsLeft") })
        failed.zip(WRONG_CHARACTERS).forEach { (event, character) ->
            JSONAssert.assertEquals(
                FileLoaderForTest.load(
                    "events/responses/streamed-accusation-failed-event.json",
                    "investigationId" to investigationId,
                    "characterId" to character,
                ),
                event.data(),
                JSONCompareMode.LENIENT,
            )
        }
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-accusation-attempts-exhausted-event.json",
                "investigationId" to investigationId,
                "characterId" to WRONG_CHARACTERS.last(),
            ),
            exhausted.data(),
            JSONCompareMode.LENIENT,
        )
        assertTrue(failed.last().id()!!.toLong() < exhausted.id()!!.toLong())

        val displayTypes = displayStream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        val leadTypes = leadStream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!.map { it.event()!! }
        val expectedTypes = listOf("accusation.failed", "accusation.failed", "accusation.attemptsExhausted", "investigation.ended")
        assertEquals(expectedTypes, displayTypes.filter { it.startsWith("accusation.") || it == "investigation.ended" })
        assertEquals(expectedTypes, leadTypes.filter { it.startsWith("accusation.") || it == "investigation.ended" })

        val exhaustedState = readState(investigationId, displayCookie, Seat.DISPLAY)
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "investigation/responses/investigation-state-display-exhausted.json",
                "investigationId" to investigationId,
                "caseId" to caseId,
            ),
            exhaustedState,
            JSONCompareMode.LENIENT,
        )

        val culprit =
            client.get().uri("/v1/api/investigations/$investigationId/culprit?seat=display")
                .cookie(Seat.DISPLAY.cookieName(investigationId), displayCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(FileLoaderForTest.load("investigation/responses/culprit-revealed.json"), culprit, JSONCompareMode.LENIENT)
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
        client: WebTestClient,
        investigationId: String,
        cookieValue: String,
        seat: Seat,
        lastEventId: Long,
        received: MutableList<ServerSentEvent<String>>,
    ): CompletableFuture<List<ServerSentEvent<String>>?> =
        client.get().uri("/v1/api/investigations/$investigationId/events?seat=${seat.role}")
            .accept(MediaType.TEXT_EVENT_STREAM)
            .header("Last-Event-ID", lastEventId.toString())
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

    private fun awaitEvents(
        received: List<ServerSentEvent<String>>,
        type: String,
        count: Int,
    ): List<ServerSentEvent<String>> {
        val deadline = System.nanoTime() + TIMEOUT.toNanos()
        while (System.nanoTime() < deadline) {
            val matching = received.filter { it.event() == type }
            if (matching.size >= count) return matching
            Thread.sleep(POLL_MILLIS)
        }
        error("Fewer than $count $type events received within $TIMEOUT")
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
        const val POLL_MILLIS = 50L
        const val LAST_STAGE_EVENT = 4L
        const val LAST_STAGE_EVENT_WITH_DISPLAY = 5L
        val WRONG_CHARACTERS = listOf("c2", "c3", "c4")
        const val MAX_ATTEMPTS = 3
        const val WRONG_CHARACTER = "c2"
        const val RIGHT_CHARACTER = "c1"
    }
}
