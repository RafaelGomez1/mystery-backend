package mystery.game.backend.investigation.investigation

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.idOf
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.investigation.events.startInvestigation
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.investigation.members.partCookieOf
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

class FindInvestigationE2ETest : AbstractE2ETest() {
    @Test
    fun `each seat reads the investigation as its role may see it, the display and the lead seeing every hint and the detective only the revealed ones`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val stage = JsonPath.read<String>(investigation, "$.progress.stage")
        val displayCode = JsonPath.read<String>(investigation, "$.displayCode")
        val leadCookie = registerLead(owner, investigationId)
        val displayCookie = registerDisplay(investigationId, displayCode)
        val detectiveCookie = registerDetective(owner, investigationId)

        val detectiveBefore = read(investigationId, detectiveCookie, Seat.DETECTIVE)
        JSONAssert.assertEquals(detectiveFile(investigationId, caseId), detectiveBefore, JSONCompareMode.LENIENT)
        assertHiddenFromDetective(detectiveBefore)
        OffsetDateTime.parse(JsonPath.read<String>(detectiveBefore, "$.startedAt"))
        val displayBefore = read(investigationId, displayCookie, Seat.DISPLAY)
        JSONAssert.assertEquals(
            FileLoaderForTest.load(
                "investigation/responses/investigation-state-display-before-reveals.json",
                "investigationId" to investigationId,
                "caseId" to caseId,
                "hintId" to HINT,
                "secondHintId" to SECOND_HINT,
            ),
            displayBefore,
            JSONCompareMode.LENIENT,
        )
        assertNoSolution(displayBefore)
        assertNoInternalIdentifiers(displayBefore)
        assertNoInternalIdentifiers(detectiveBefore)

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal").exchange().expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/reveal").exchange().expectStatus().isNoContent

        val displayAfter = read(investigationId, displayCookie, Seat.DISPLAY)
        JSONAssert.assertEquals(afterRevealsFile(investigationId, caseId), displayAfter, JSONCompareMode.LENIENT)
        assertEquals(1, JsonPath.read<List<Any>>(displayAfter, "$.currentStage.hints[?(@.revealed == true)]").size)
        val leadAfter = read(investigationId, leadCookie, Seat.LEAD)
        JSONAssert.assertEquals(afterRevealsFile(investigationId, caseId), leadAfter, JSONCompareMode.LENIENT)
        assertNoInternalIdentifiers(displayAfter)
        assertNoInternalIdentifiers(leadAfter)

        val detectiveAfter = read(investigationId, detectiveCookie, Seat.DETECTIVE)
        JSONAssert.assertEquals(detectiveAfterHintFile(investigationId, caseId), detectiveAfter, JSONCompareMode.LENIENT)
        assertHiddenFromDetective(detectiveAfter)
        assertNoInternalIdentifiers(detectiveAfter)
    }

    @Test
    fun `a browser holding the three seat cookies of one investigation is served as the seat each request names`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val stage = JsonPath.read<String>(investigation, "$.progress.stage")
        val displayCode = JsonPath.read<String>(investigation, "$.displayCode")
        val leadCookie = registerLead(owner, investigationId)
        val displayCookie = registerDisplay(investigationId, displayCode)
        val detectiveCookie = registerDetective(owner, investigationId)
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$stage/hints/$HINT/reveal").exchange().expectStatus().isNoContent
        val browser = { seat: String, path: String ->
            client.get().uri("/v1/api/investigations/$investigationId$path?seat=$seat")
                .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
                .cookie(Seat.DISPLAY.cookieName(investigationId), displayCookie)
                .cookie(Seat.DETECTIVE.cookieName(investigationId), detectiveCookie)
                .exchange()
        }
        val hints = { seat: String ->
            JsonPath.read<List<Any>>(
                browser(seat, "").expectStatus().isOk.expectBody(String::class.java).returnResult().responseBody!!,
                "$.currentStage.hints",
            )
        }

        assertEquals(2, hints("lead").size)
        assertEquals(2, hints("display").size)
        assertEquals(1, hints("detective").size)
        browser("lead", "/members").expectStatus().isOk
        browser("display", "/members").expectStatus().isOk
        browser("detective", "/members").expectStatus().isForbidden
        browser("lead", "/phone").expectStatus().isForbidden
        browser("display", "/phone").expectStatus().isOk
        client.get().uri("/v1/api/investigations/$investigationId")
            .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
            .exchange().expectStatus().isUnauthorized
        client.get().uri("/v1/api/investigations/$investigationId?seat=display")
            .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
            .exchange().expectStatus().isUnauthorized
        client.get().uri("/v1/api/investigations/$investigationId?seat=admin")
            .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
            .exchange().expectStatus().isUnauthorized
        client.get().uri("/v1/api/investigations/$investigationId?seat=lead")
            .cookie(Seat.LEAD.cookieName(investigationId), displayCookie)
            .exchange().expectStatus().isUnauthorized
    }

    private fun detectiveFile(
        investigationId: String,
        caseId: String,
    ): String =
        FileLoaderForTest.load(
            "investigation/responses/investigation-state-detective.json",
            "investigationId" to investigationId,
            "caseId" to caseId,
        )

    private fun detectiveAfterHintFile(
        investigationId: String,
        caseId: String,
    ): String =
        FileLoaderForTest.load(
            "investigation/responses/investigation-state-detective-after-hint.json",
            "investigationId" to investigationId,
            "caseId" to caseId,
            "hintId" to HINT,
        )

    private fun afterRevealsFile(
        investigationId: String,
        caseId: String,
    ): String =
        FileLoaderForTest.load(
            "investigation/responses/investigation-state-display-after-reveals.json",
            "investigationId" to investigationId,
            "caseId" to caseId,
            "hintId" to HINT,
            "secondHintId" to SECOND_HINT,
        )

    private fun assertHiddenFromDetective(body: String) {
        listOf("$..hintsUsed", "$..accusationAttemptsLeft", "$..accusationStartedAt", "$..accusedCharacters", "$..revealed", "$..solution").forEach { path ->
            assertEquals(emptyList<Any>(), JsonPath.read<List<Any>>(body, path), "a detective must not see $path")
        }
    }

    private fun assertNoSolution(body: String) {
        assertEquals(emptyList<Any>(), JsonPath.read<List<Any>>(body, "$..solution"), "the solution must stay hidden before the reveals")
    }

    private fun assertNoInternalIdentifiers(body: String) {
        listOf("$..displayCode", "$..userId", "$..ownerId").forEach { path ->
            assertEquals(emptyList<Any>(), JsonPath.read<List<Any>>(body, path), "the state must not expose $path")
        }
    }

    private fun read(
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

    private fun registerDisplay(
        investigationId: String,
        displayCode: String,
    ): String {
        val result =
            client.post().uri("/v1/api/investigations/members/display")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-display.json", "displayCode" to displayCode))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        return partCookieOf(result, investigationId, Seat.DISPLAY).value
    }

    private fun registerDetective(
        owner: WebTestClient,
        investigationId: String,
    ): String {
        val invite =
            owner.post().uri("/v1/api/investigations/$investigationId/invite-code")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        val result =
            client.post().uri("/v1/api/investigations/members/detective")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(FileLoaderForTest.load("members/requests/register-detective.json", "inviteCode" to JsonPath.read<String>(invite, "$.code")))
                .exchange()
                .expectStatus().isCreated
                .expectBody(String::class.java)
                .returnResult()
        return partCookieOf(result, investigationId, Seat.DETECTIVE).value
    }

    private companion object {
        const val HINT = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"
        const val SECOND_HINT = "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0002"
    }
}
