package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class RevealSolutionE2ETest : AbstractE2ETest() {
    @Test
    fun `the owner reveals the solution then unlocks the next stage and the lead and a detective read both events`() {
        val userId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(userId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, userId)
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val firstStage = JsonPath.read<String>(investigation, "$.progress.stage")
        assertEquals("s1", firstStage)
        val leadCookie = registerLead(owner, investigationId)
        val detectiveCookie = registerDetective(client, owner, investigationId)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/reveal")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/unlock")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/unlock")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/reveal")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val existing =
            owner.post().uri("/v1/api/investigations")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("investigation/requests/create-investigation.json", "caseId" to caseId))
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "investigation/responses/investigation-on-stage.json",
                "investigationId" to investigationId,
                "caseId" to caseId,
                "userId" to userId,
                "stage" to "s2",
            ),
            existing,
            JSONCompareMode.LENIENT,
        )

        listOf(Seat.LEAD to leadCookie, Seat.DETECTIVE to detectiveCookie).forEach { (seat, cookie) ->
            val events =
                openStream(client, investigationId, cookie, seat, lastEventId = 2, firstEventSeen = CompletableFuture(), count = 2)
                    .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

            assertEquals(listOf("3", "5"), events.map { it.id() }, "seat=$seat")
            assertEquals(listOf("stage.solutionRevealed", "stage.unlocked"), events.map { it.event() }, "seat=$seat")
            JSONAssert.assertEquals(
                FileLoaderForTest.load(
                    "events/responses/streamed-stage-solution-revealed-event.json",
                    "investigationId" to investigationId,
                    "sequence" to "3",
                    "stage" to "s1",
                    "replayed" to "true",
                ),
                events[0].data(),
                JSONCompareMode.LENIENT,
            )
            JSONAssert.assertEquals(
                FileLoaderForTest.load(
                    "events/responses/streamed-stage-unlocked-event.json",
                    "investigationId" to investigationId,
                    "sequence" to "5",
                    "stage" to "s2",
                    "replayed" to "true",
                ),
                events[1].data(),
                JSONCompareMode.LENIENT,
            )
        }
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
