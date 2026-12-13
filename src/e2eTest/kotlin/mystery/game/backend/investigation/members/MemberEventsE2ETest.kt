package mystery.game.backend.investigation.members

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.idOf
import mystery.game.backend.investigation.events.openStream
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.investigation.events.startInvestigation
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

class MemberEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead with its stream open is told when a detective joins and when the owner removes the detective`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = idOf(startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId))
        val leadCookie = registerLead(owner, investigationId)

        val leadJoinedSeen = CompletableFuture<Unit>()
        val received = openStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 0, firstEventSeen = leadJoinedSeen, count = 3)
        leadJoinedSeen.get(TIMEOUT.seconds, TimeUnit.SECONDS)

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
        val detective =
            client.post().uri("/v1/api/investigations/members/detective")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-detective.json", "inviteCode" to inviteCode))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val detectiveId = JsonPath.read<String>(detective, "$.id")
        val detectiveName = JsonPath.read<String>(detective, "$.name")

        val listed =
            client.get().uri("/v1/api/investigations/$investigationId/members?seat=lead")
                .accept(MediaType.APPLICATION_JSON)
                .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        assertEquals(listOf("LEAD", "DETECTIVE"), JsonPath.read<List<String>>(listed, "$[*].role"))
        assertEquals(detectiveId, JsonPath.read<String>(listed, "$[1].id"))

        owner.delete().uri("/v1/api/investigations/$investigationId/members/$detectiveId")
            .exchange()
            .expectStatus().isNoContent

        val events = received.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!
        val leadId = JsonPath.read<String>(listed, "$[0].id")
        assertEquals(listOf("member.joined", "member.joined", "member.removed"), events.map { it.event() })
        assertEquals(listOf("1", "2", "3"), events.map { it.id() })
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-lead-joined-event.json",
                "investigationId" to investigationId,
                "sequence" to "1",
                "memberId" to leadId,
                "replayed" to "true",
            ),
            events[0].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-detective-joined-event.json",
                "investigationId" to investigationId,
                "sequence" to "2",
                "memberId" to detectiveId,
                "detectiveName" to detectiveName,
                "replayed" to "false",
            ),
            events[1].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-member-removed-event.json",
                "investigationId" to investigationId,
                "sequence" to "3",
                "memberId" to detectiveId,
                "replayed" to "false",
            ),
            events[2].data(),
            JSONCompareMode.LENIENT,
        )
    }

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
