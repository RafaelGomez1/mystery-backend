package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals

class RecordAndListInvestigationEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `a client can record an event of an investigation and then list it`() {
        val owner = clientAuthenticatedAs(UUID.randomUUID().toString())
        val investigationId = startInvestigation(owner)
        val stage = "stage-${UUID.randomUUID()}"

        owner.post().uri("/v1/api/investigations/$investigationId/events")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("events/requests/record-stage-unlocked.json", "stage" to stage))
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val listed =
            client.get().uri("/v1/api/investigations/$investigationId/events/history")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/stage-unlocked-event.json",
                "investigationId" to investigationId,
                "stage" to stage,
            ),
            listed,
            JSONCompareMode.LENIENT,
        )
        assertEquals(1, JsonPath.read<List<Any>>(listed, "$").size)
        OffsetDateTime.parse(JsonPath.read<String>(listed, "$[0].createdAt"))
    }

    private fun startInvestigation(owner: WebTestClient): String {
        val started =
            owner.post().uri("/v1/api/investigations")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(
                    FileLoaderForTest.load(
                        "investigation/requests/create-investigation.json",
                        "caseId" to UUID.randomUUID().toString(),
                    ),
                )
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        return JsonPath.read(started, "$.id")
    }
}
