package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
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
import kotlin.test.assertTrue

class PhoneEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `revealing a hint delivers its immediate phone message and then its delayed phone call on the lead stream`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(owner, ownerId, "cases/requests/create-case-with-phone-events.json")
        val investigationId = idOf(investigation)
        val stage = JsonPath.read<String>(investigation, "$.progress.stage")
        val leadCookie = registerLead(owner, investigationId)
        val seen = CompletableFuture<Unit>()
        val stream = openStream(client, investigationId, leadCookie, lastEventId = 0, firstEventSeen = seen, count = 3)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val events = stream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(listOf("1", "2", "3"), events.map { it.id() })
        assertEquals(listOf("stage.hintRevealed", "phone.messageReceived", "phone.callReceived"), events.map { it.event() })
        JSONAssert.assertEquals(
            FileLoaderForTest.load("events/responses/streamed-phone-message-event.json", "investigationId" to investigationId),
            events[1].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-phone-call-event.json",
                "investigationId" to investigationId,
                "sequence" to "3",
                "phoneEventId" to "p2",
                "entryNumber" to "2",
            ),
            events[2].data(),
            JSONCompareMode.LENIENT,
        )
        val entries = readPhone(investigationId, leadCookie)
        JSONAssert.assertEquals(FileLoaderForTest.load("phone/responses/phone-entries-message-and-call.json"), entries, JSONCompareMode.LENIENT)
        assertEquals(listOf(1, 2), JsonPath.read<List<Int>>(entries, "$.entries[*].number"))
        JsonPath.read<List<String>>(entries, "$.entries[*].receivedAt").forEach { OffsetDateTime.parse(it) }
        val hintRevealedAt = createdAt(events[0].data()!!)
        val callReceivedAt = createdAt(events[2].data()!!)
        assertTrue(
            !callReceivedAt.isBefore(hintRevealedAt.plusSeconds(DELAY_SECONDS)),
            "the delayed call was recorded $hintRevealedAt -> $callReceivedAt, before its delay elapsed",
        )
    }

    @Test
    fun `only the phone events of the current stage arrive and those of the next stage arrive once it is unlocked`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(owner, ownerId, "cases/requests/create-case-with-phone-events-on-two-stages.json")
        val investigationId = idOf(investigation)
        val firstStage = JsonPath.read<String>(investigation, "$.progress.stage")
        assertEquals("s1", firstStage)
        val leadCookie = registerLead(owner, investigationId)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent

        val afterHint =
            openStream(client, investigationId, leadCookie, lastEventId = 0, firstEventSeen = CompletableFuture(), count = 2)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(listOf("stage.hintRevealed", "phone.messageReceived"), afterHint.map { it.event() })
        assertEquals("p1", JsonPath.read<String>(afterHint[1].data()!!, "$.payload.phoneEventId"))
        assertEquals(1, JsonPath.read<Int>(afterHint[1].data()!!, "$.payload.entryNumber"))
        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-message-only.json"),
            readPhone(investigationId, leadCookie),
            JSONCompareMode.LENIENT,
        )

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/reveal")
            .exchange()
            .expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/unlock")
            .exchange()
            .expectStatus().isNoContent

        val all =
            openStream(client, investigationId, leadCookie, lastEventId = 0, firstEventSeen = CompletableFuture(), count = 5)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(
            listOf("stage.hintRevealed", "phone.messageReceived", "stage.solutionRevealed", "stage.unlocked", "phone.callReceived"),
            all.map { it.event() },
        )
        assertEquals(listOf("1", "2", "3", "4", "5"), all.map { it.id() })
        assertEquals(listOf("p1", "p3"), all.mapNotNull { JsonPath.read<String?>(it.data()!!, "$.payload.phoneEventId") })
        JSONAssert.assertEquals(
            FileLoaderForTest.load("events/responses/streamed-phone-message-event.json", "investigationId" to investigationId),
            all[1].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-phone-call-event.json",
                "investigationId" to investigationId,
                "sequence" to "5",
                "phoneEventId" to "p3",
                "entryNumber" to "2",
            ),
            all[4].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-call-only.json", "phoneEventId" to "p3"),
            readPhone(investigationId, leadCookie, "?after=1&limit=10"),
            JSONCompareMode.LENIENT,
        )
    }

    @Test
    fun `a freshly started investigation has an empty phone for its lead`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigationId = idOf(startInvestigation(owner, ownerId))
        val leadCookie = registerLead(owner, investigationId)

        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-empty.json"),
            readPhone(investigationId, leadCookie),
            JSONCompareMode.STRICT,
        )
    }

    private fun readPhone(
        investigationId: String,
        cookieValue: String,
        query: String = "",
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId/phone/entries$query")
            .cookie("part-$investigationId", cookieValue)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private fun createdAt(data: String): OffsetDateTime = OffsetDateTime.parse(JsonPath.read<String>(data, "$.createdAt"))

    private companion object {
        const val HINT = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"
        const val DELAY_SECONDS = 3L
        val TIMEOUT: Duration = Duration.ofSeconds(20)
    }
}
