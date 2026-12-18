package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import java.time.Duration
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class RevealHintE2ETest : AbstractE2ETest() {
    @Test
    fun `the owner reveals a hint of the first stage and the lead reads the recorded event`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val stage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val events =
            openStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 2, firstEventSeen = CompletableFuture(), count = 1)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        val event = events.single()
        assertEquals("3", event.id())
        assertEquals("stage.hintRevealed", event.event())
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-hint-revealed-event.json",
                "investigationId" to investigationId,
                "sequence" to "3",
                "stage" to stage,
                "hint" to HINT,
                "replayed" to "true",
            ),
            event.data(),
            JSONCompareMode.LENIENT,
        )
        OffsetDateTime.parse(JsonPath.read<String>(event.data()!!, "$.createdAt"))
    }

    private companion object {
        const val HINT = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
