package mystery.game.backend.investigation.events

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import java.time.Duration
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class StreamInvestigationEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead replays what it missed and then receives new events as they are recorded`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = idOf(startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId))
        val leadCookie = registerLead(owner, investigationId)
        val missedStage = "stage-${UUID.randomUUID()}"
        val liveStage = "stage-${UUID.randomUUID()}"
        recordStageUnlocked(owner, investigationId, missedStage)

        val replayedSeen = CompletableFuture<Unit>()
        val received = openStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 1, firstEventSeen = replayedSeen, count = 2)

        replayedSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)
        recordStageUnlocked(owner, investigationId, liveStage)
        val events = received.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertStreamed(events[0], investigationId, sequence = 2, stage = missedStage, replayed = true)
        assertStreamed(events[1], investigationId, sequence = 3, stage = liveStage, replayed = false)
    }

    @Test
    fun `a client can record an event of an investigation and then replay it through the stream`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = idOf(startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId))
        val leadCookie = registerLead(owner, investigationId)
        val stage = "stage-${UUID.randomUUID()}"
        recordStageUnlocked(owner, investigationId, stage)

        val events =
            openStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 1, firstEventSeen = CompletableFuture(), count = 1)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertStreamed(events.single(), investigationId, sequence = 2, stage = stage, replayed = true)
        val data = events.single().data()!!
        assertEquals(investigationId, JsonPath.read<String>(data, "$.investigationId"))
        OffsetDateTime.parse(JsonPath.read<String>(data, "$.createdAt"))
    }

    @Test
    fun `the display registered with the display code receives the events meant for it`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val displayCode = JsonPath.read<String>(investigation, "$.displayCode")
        val revealedStage = "stage-${UUID.randomUUID()}"
        val unlockedStage = "stage-${UUID.randomUUID()}"
        recordStageSolutionRevealed(owner, investigationId, revealedStage)
        recordStageUnlocked(owner, investigationId, unlockedStage)

        val registered =
            client.post().uri("/v1/api/investigations/members/display")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-display.json", "displayCode" to displayCode))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        val displayCookie = registered.responseCookies.getFirst(Seat.DISPLAY.cookieName(investigationId))!!.value

        val events =
            openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 0, firstEventSeen = CompletableFuture(), count = 2)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals("stage.solutionRevealed", events[0].event())
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-stage-solution-revealed-event.json",
                "investigationId" to investigationId,
                "sequence" to "1",
                "stage" to revealedStage,
                "replayed" to "true",
            ),
            events[0].data(),
            JSONCompareMode.LENIENT,
        )
        assertStreamed(events[1], investigationId, sequence = 2, stage = unlockedStage, replayed = true)
    }

    @Test
    fun `the display with its stream open is told which note the lead added to the board`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val displayCookie = registerDisplay(investigationId, JsonPath.read(investigation, "$.displayCode"))
        val noteId = UUID.randomUUID().toString()
        val recordedStage = "stage-${UUID.randomUUID()}"
        recordStageSolutionRevealed(owner, investigationId, recordedStage)

        val backlogSeen = CompletableFuture<Unit>()
        val received = openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 1, firstEventSeen = backlogSeen, count = 2)
        backlogSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)
        owner.post().uri("/v1/api/investigations/$investigationId/board/notes")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("investigation/requests/add-general-board-note.json", "noteId" to noteId))
            .exchange()
            .expectStatus().isNoContent
        val events = received.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals("3", events[1].id())
        assertEquals("board.noteAdded", events[1].event())
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-board-note-added-event.json",
                "investigationId" to investigationId,
                "sequence" to "3",
                "noteId" to noteId,
                "replayed" to "false",
            ),
            events[1].data(),
            JSONCompareMode.LENIENT,
        )
    }

    @Test
    fun `the stream of a detective removed by the lead completes while the lead stays connected`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = idOf(startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId))
        recordStageUnlocked(owner, investigationId, "stage-${UUID.randomUUID()}")
        val inviteCode =
            JsonPath.read<String>(
                owner.post().uri("/v1/api/investigations/$investigationId/invite-code")
                    .exchange()
                    .expectStatus().isOk
                    .expectBody(String::class.java)
                    .returnResult()
                    .responseBody!!,
                "$.code",
            )
        val registered =
            client.post().uri("/v1/api/investigations/members/detective")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-detective.json", "inviteCode" to inviteCode))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        val detectiveCookie = registered.responseCookies.getFirst(Seat.DETECTIVE.cookieName(investigationId))!!.value
        val detectiveId = JsonPath.read<String>(registered.responseBody!!, "$.id")
        val detectiveSeen = CompletableFuture<Unit>()
        val detectiveStream = openStreamUntilClosed(client, investigationId, detectiveCookie, Seat.DETECTIVE, lastEventId = 0, firstEventSeen = detectiveSeen)
        detectiveSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)

        owner.delete().uri("/v1/api/investigations/$investigationId/members/$detectiveId")
            .exchange()
            .expectStatus().isNoContent

        val events = detectiveStream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!
        assertEquals(1, events.size)
    }

    private fun registerDisplay(
        investigationId: String,
        displayCode: String,
    ): String =
        client.post().uri("/v1/api/investigations/members/display")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("members/requests/register-display.json", "displayCode" to displayCode))
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()
            .responseCookies.getFirst(Seat.DISPLAY.cookieName(investigationId))!!.value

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
