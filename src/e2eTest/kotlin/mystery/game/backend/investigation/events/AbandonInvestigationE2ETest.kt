package mystery.game.backend.investigation.events

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import java.time.Duration
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class AbandonInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `abandoning the investigation ends the event stream of the lead and of the display`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val leadCookie = registerLead(owner, investigationId)
        val displayCookie = registerDisplay(investigationId, JsonPath.read(investigation, "$.displayCode"))
        recordStageUnlocked(owner, investigationId, "stage-${UUID.randomUUID()}")

        val leadSeen = CompletableFuture<Unit>()
        val displaySeen = CompletableFuture<Unit>()
        val leadStream = openStreamUntilClosed(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 2, firstEventSeen = leadSeen)
        val displayStream = openStreamUntilClosed(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 2, firstEventSeen = displaySeen)
        leadSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)
        displaySeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)

        abandonInvestigation(owner, investigationId)

        listOf(leadStream, displayStream).forEach { stream ->
            val events = stream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!
            assertEquals(listOf("stage.unlocked", "investigation.canceled"), events.map { it.event() })
            val canceled = events.last()
            assertEquals("4", canceled.id())
            JSONAssert.assertEquals(
                FileLoaderForTest.load(
                    "events/responses/streamed-investigation-canceled-event.json",
                    "investigationId" to investigationId,
                    "sequence" to "4",
                    "replayed" to "false",
                ),
                canceled.data(),
                JSONCompareMode.LENIENT,
            )
            OffsetDateTime.parse(JsonPath.read<String>(canceled.data()!!, "$.createdAt"))
        }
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

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
