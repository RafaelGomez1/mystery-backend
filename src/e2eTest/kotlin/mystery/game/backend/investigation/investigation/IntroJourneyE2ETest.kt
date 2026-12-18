package mystery.game.backend.investigation.investigation

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.FIRST_STAGE
import mystery.game.backend.investigation.events.finishIntro
import mystery.game.backend.investigation.events.idOf
import mystery.game.backend.investigation.events.openStream
import mystery.game.backend.investigation.events.registerDisplay
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCatalogueCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import mystery.game.backend.shared.purchaseCase
import mystery.game.backend.shared.storeIntroVideo
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.http.MediaType
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IntroJourneyE2ETest : AbstractE2ETest() {
    @Test
    fun `an investigation starts on the intro, the lead starts it, the display reads its url and finishes it and the first stage unlocks`() {
        val admin = clientAuthenticatedAsAdmin()
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val catalogueCase = createCatalogueCase(admin)
        storeIntroVideo(admin, catalogueCase.id)
        admin.post().uri("/v1/api/catalogue/cases/${catalogueCase.id}/publish").exchange().expectStatus().isNoContent
        val caseId = purchaseCase(owner, catalogueCase.id)
        val investigation =
            owner.post().uri("/v1/api/investigations")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("investigation/requests/create-investigation.json", "caseId" to caseId))
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val investigationId = idOf(investigation)
        val displayCookie = registerDisplay(client, investigationId, JsonPath.read(investigation, "$.displayCode"))

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/investigation-state-intro-not-started.json", "investigationId" to investigationId, "caseId" to caseId),
            readState(investigationId, displayCookie),
            JSONCompareMode.LENIENT,
        )
        val notStarted = readIntro(investigationId, displayCookie)
        JSONAssert.assertEquals(FileLoaderForTest.load("investigation/responses/intro-not-started.json"), notStarted, JSONCompareMode.STRICT)

        owner.post().uri("/v1/api/investigations/$investigationId/intro/start")
            .exchange()
            .expectStatus().isNoContent
            .expectBody().isEmpty

        val started = readIntro(investigationId, displayCookie)
        assertEquals("STARTED", JsonPath.read<String>(started, "$.phase"))
        val url = JsonPath.read<String>(started, "$.url")
        assertTrue(url.contains("/${catalogueCase.caseReference}/intro/intro.mp4"), "Unexpected intro url ${url.substringBefore('?')}")
        assertTrue(url.contains("X-Amz-Signature="), "The intro url carries no signature")

        finishIntro(client, investigationId, Seat.DISPLAY, displayCookie)

        val finished = readIntro(investigationId, displayCookie)
        JSONAssert.assertEquals(FileLoaderForTest.load("investigation/responses/intro-finished.json"), finished, JSONCompareMode.STRICT)
        assertFalse(finished.contains("url"), "A finished intro exposes no url")
        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/investigation-state-first-stage-after-intro.json", "investigationId" to investigationId, "caseId" to caseId),
            readState(investigationId, displayCookie),
            JSONCompareMode.LENIENT,
        )

        val events =
            openStream(client, investigationId, displayCookie, Seat.DISPLAY, lastEventId = 1, firstEventSeen = CompletableFuture(), count = 2)
                .get(TIMEOUT.seconds, TimeUnit.SECONDS)!!
        assertEquals(listOf("2", "3"), events.map { it.id() })
        assertEquals(listOf("investigation.introStarted", "stage.unlocked"), events.map { it.event() })
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "events/responses/streamed-stage-unlocked-event.json",
                "investigationId" to investigationId,
                "sequence" to "3",
                "stage" to FIRST_STAGE,
                "replayed" to "true",
            ),
            events[1].data(),
            JSONCompareMode.LENIENT,
        )
    }

    private fun readIntro(
        investigationId: String,
        displayCookie: String,
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId/intro?seat=display")
            .cookie(Seat.DISPLAY.cookieName(investigationId), displayCookie)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private fun readState(
        investigationId: String,
        displayCookie: String,
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId?seat=display")
            .cookie(Seat.DISPLAY.cookieName(investigationId), displayCookie)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(15)
    }
}
