package mystery.game.backend.investigation.events

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.JsonPath
import com.jayway.jsonpath.Option
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import java.net.URI
import java.time.Duration
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhoneEventsE2ETest : AbstractE2ETest() {
    @Test
    fun `revealing a hint delivers its immediate phone message and then its delayed phone call on the display stream`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId, "catalogue/requests/create-catalogue-case-with-phone-events.json")
        val investigationId = idOf(investigation)
        val stage = FIRST_STAGE
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))
        finishIntro(client, investigationId, Seat.DISPLAY, displayCookie)
        val seen = CompletableFuture<Unit>()
        val stream = openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 2, firstEventSeen = seen, count = 4)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val events = stream.get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(listOf("3", "4", "5", "6"), events.map { it.id() })
        assertEquals(
            listOf("stage.hintRevealed", "phone.messageReceived", "phone.messageReceived", "phone.callReceived"),
            events.map { it.event() },
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load("events/responses/streamed-phone-message-event.json", "investigationId" to investigationId, "sequence" to "4"),
            events[1].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-phone-call-event.json",
                "investigationId" to investigationId,
                "sequence" to "6",
                "phoneEventId" to "p2",
            ),
            events[3].data(),
            JSONCompareMode.LENIENT,
        )
        val entries = readPhone(investigationId, displayCookie)
        assertAudioUrlsOnlyOnAudioEntries(entries)
        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-message-and-call.json"),
            withoutGeneratedValues(entries),
            JSONCompareMode.STRICT,
        )
        assertEquals(listOf(1, 2, 3), JsonPath.read<List<Int>>(entries, "$.entries[*].number"))
        assertSignedAudioUrl(JsonPath.read(entries, "$.entries[1].content.audioUrl"), "p3")
        assertSignedAudioUrl(JsonPath.read(entries, "$.entries[2].audioUrl"), "p2")
        JsonPath.read<List<String>>(entries, "$.entries[*].receivedAt").forEach { OffsetDateTime.parse(it) }
        val hintRevealedAt = createdAt(events[0].data()!!)
        val callReceivedAt = createdAt(events[3].data()!!)
        assertTrue(
            !callReceivedAt.isBefore(hintRevealedAt.plusSeconds(DELAY_SECONDS)),
            "the delayed call was recorded $hintRevealedAt -> $callReceivedAt, before its delay elapsed",
        )
    }

    @Test
    fun `only the phone events of the current stage arrive and those of the next stage arrive once it is unlocked`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId, "catalogue/requests/create-catalogue-case-with-phone-events-on-two-stages.json")
        val investigationId = idOf(investigation)
        val firstStage = FIRST_STAGE
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))
        finishIntro(client, investigationId, Seat.DISPLAY, displayCookie)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent

        val afterHint =
            openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 2, firstEventSeen = CompletableFuture(), count = 2)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(listOf("stage.hintRevealed", "phone.messageReceived"), afterHint.map { it.event() })
        assertEquals("p1", JsonPath.read<String>(afterHint[1].data()!!, "$.payload.phoneEventId"))
        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-message-only.json"),
            readPhone(investigationId, displayCookie),
            JSONCompareMode.LENIENT,
        )

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/reveal")
            .exchange()
            .expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/unlock")
            .exchange()
            .expectStatus().isNoContent

        val all =
            openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 2, firstEventSeen = CompletableFuture(), count = 5)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(
            listOf("stage.hintRevealed", "phone.messageReceived", "stage.solutionRevealed", "stage.unlocked", "phone.callReceived"),
            all.map { it.event() },
        )
        assertEquals(listOf("3", "4", "5", "6", "7"), all.map { it.id() })
        assertEquals(listOf("p1", "p3"), all.mapNotNull { JsonPath.read<String?>(it.data()!!, "$.payload.phoneEventId") })
        JSONAssert.assertEquals(
            FileLoaderForTest.load("events/responses/streamed-phone-message-event.json", "investigationId" to investigationId, "sequence" to "4"),
            all[1].data(),
            JSONCompareMode.LENIENT,
        )
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-phone-call-event.json",
                "investigationId" to investigationId,
                "sequence" to "7",
                "phoneEventId" to "p3",
            ),
            all[4].data(),
            JSONCompareMode.LENIENT,
        )
        val afterFirst = readPhone(investigationId, displayCookie, "&after=1&limit=10")
        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-call-only.json", "phoneEventId" to "p3"),
            withoutGeneratedValues(afterFirst),
            JSONCompareMode.STRICT,
        )
        assertSignedAudioUrl(JsonPath.read(afterFirst, "$.entries[0].audioUrl"), "p3")
    }

    @Test
    fun `a freshly started investigation has an empty phone for its display`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))

        JSONAssert.assertEquals(
            FileLoaderForTest.load("phone/responses/phone-entries-empty.json"),
            readPhone(investigationId, displayCookie),
            JSONCompareMode.STRICT,
        )
    }

    @Test
    fun `the lead stream skips the phone events and carries the events the lead may see`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId, "catalogue/requests/create-catalogue-case-with-phone-events.json")
        val investigationId = idOf(investigation)
        val stage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal")
            .exchange()
            .expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/reveal")
            .exchange()
            .expectStatus().isNoContent

        val events =
            openStream(client, investigationId, leadCookie, Seat.LEAD, lastEventId = 2, firstEventSeen = CompletableFuture(), count = 2)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!

        assertEquals(listOf("stage.hintRevealed", "stage.solutionRevealed"), events.map { it.event() })
    }

    private fun readPhone(
        investigationId: String,
        cookieValue: String,
        query: String = "",
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId/phone?seat=display$query")
            .cookie(Seat.DISPLAY.cookieName(investigationId), cookieValue)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private fun withoutGeneratedValues(entries: String): String =
        JsonPath.using(Configuration.defaultConfiguration().addOptions(Option.SUPPRESS_EXCEPTIONS))
            .parse(entries)
            .delete("$.entries[*].audioUrl")
            .delete("$.entries[*].content.audioUrl")
            .delete("$.entries[*].receivedAt")
            .jsonString()

    private fun assertAudioUrlsOnlyOnAudioEntries(entries: String) {
        val document = JsonPath.parse(entries)
        assertEquals("text", document.read<String>("$.entries[0].content.type"))
        assertEquals(emptyList(), document.read<List<Any>>("$.entries[0]..audioUrl"), "the text message carries an audioUrl")
        assertEquals(listOf("$['entries'][1]['content']['audioUrl']", "$['entries'][2]['audioUrl']").sorted(), allAudioUrlPaths(entries).sorted())
    }

    private fun allAudioUrlPaths(entries: String): List<String> =
        JsonPath.using(Configuration.defaultConfiguration().addOptions(Option.AS_PATH_LIST))
            .parse(entries)
            .read("$..audioUrl")

    private fun assertSignedAudioUrl(
        audioUrl: String,
        phoneEventId: String,
    ) {
        val uri = URI.create(audioUrl)
        assertTrue(uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank(), "not an absolute url: the audio url has scheme ${uri.scheme}")
        assertTrue(uri.path.endsWith("/phone/$phoneEventId.mp3"), "unexpected audio url path ${uri.path}")
        assertTrue(uri.rawQuery.orEmpty().split("&").any { it.substringBefore("=").contains("signature", ignoreCase = true) }, "the audio url carries no signature parameter")
    }

    private fun createdAt(data: String): OffsetDateTime = OffsetDateTime.parse(JsonPath.read<String>(data, "$.createdAt"))

    private companion object {
        const val HINT = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"
        const val DELAY_SECONDS = 3L
        val TIMEOUT: Duration = Duration.ofSeconds(20)
    }
}
