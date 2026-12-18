package mystery.game.backend.investigation.events

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.members.Seat
import mystery.game.backend.investigation.members.partCookieOf
import mystery.game.backend.shared.purchaseNewCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID
import java.util.concurrent.CompletableFuture

fun startInvestigation(
    admin: WebTestClient,
    owner: WebTestClient,
    ownerId: String,
    caseRequestFile: String = "catalogue/requests/create-catalogue-case.json",
): String =
    owner.post().uri("/v1/api/investigations")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(
            FileLoaderForTest.load(
                "investigation/requests/create-investigation.json",
                "caseId" to purchaseNewCase(admin, owner, caseRequestFile),
            ),
        )
        .exchange()
        .expectStatus().isOk
        .expectBody(String::class.java)
        .returnResult()
        .responseBody!!

fun registerLead(
    owner: WebTestClient,
    investigationId: String,
): String {
    val created =
        owner.post().uri("/v1/api/investigations/$investigationId/members/lead")
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java)
            .returnResult()
    return created.responseCookies.getFirst(Seat.LEAD.cookieName(investigationId))!!.value
}

fun registerDisplay(
    client: WebTestClient,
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

fun registerDetective(
    client: WebTestClient,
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

const val FIRST_STAGE = "s1"

fun finishIntro(
    client: WebTestClient,
    investigationId: String,
    seat: Seat,
    cookieValue: String,
) {
    client.post().uri("/v1/api/investigations/$investigationId/intro/finish?seat=${seat.role}")
        .cookie(seat.cookieName(investigationId), cookieValue)
        .exchange()
        .expectStatus().isNoContent
}

fun recordStageUnlocked(
    owner: WebTestClient,
    investigationId: String,
    stage: String,
) = record(owner, investigationId, "events/requests/record-stage-unlocked.json", stage)

fun recordStageSolutionRevealed(
    owner: WebTestClient,
    investigationId: String,
    stage: String,
) = record(owner, investigationId, "events/requests/record-stage-solution-revealed.json", stage)

private fun record(
    owner: WebTestClient,
    investigationId: String,
    requestFile: String,
    stage: String,
) {
    owner.post().uri("/v1/api/investigations/$investigationId/events")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(FileLoaderForTest.load(requestFile, "stage" to stage))
        .exchange()
        .expectStatus().isNoContent
}

fun openStream(
    client: WebTestClient,
    investigationId: String,
    cookieValue: String,
    seat: Seat,
    lastEventId: Long,
    firstEventSeen: CompletableFuture<Unit>,
    count: Long,
): CompletableFuture<List<ServerSentEvent<String>>?> =
    client.get().uri("/v1/api/investigations/$investigationId/events?seat=${seat.role}")
        .accept(MediaType.TEXT_EVENT_STREAM)
        .header("Last-Event-ID", lastEventId.toString())
        .cookie(seat.cookieName(investigationId), cookieValue)
        .exchange()
        .expectStatus().isOk
        .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
        .responseBody
        .filter { it.data() != null }
        .doOnNext { firstEventSeen.complete(Unit) }
        .take(count)
        .collectList()
        .toFuture()

fun abandonInvestigation(
    owner: WebTestClient,
    investigationId: String,
) {
    owner.post().uri("/v1/api/investigations/$investigationId/abandon")
        .exchange()
        .expectStatus().isNoContent
}

fun openStreamUntilClosed(
    client: WebTestClient,
    investigationId: String,
    cookieValue: String,
    seat: Seat,
    lastEventId: Long,
    firstEventSeen: CompletableFuture<Unit>,
): CompletableFuture<List<ServerSentEvent<String>>?> =
    client.get().uri("/v1/api/investigations/$investigationId/events?seat=${seat.role}")
        .accept(MediaType.TEXT_EVENT_STREAM)
        .header("Last-Event-ID", lastEventId.toString())
        .cookie(seat.cookieName(investigationId), cookieValue)
        .exchange()
        .expectStatus().isOk
        .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
        .responseBody
        .filter { it.data() != null }
        .doOnNext { firstEventSeen.complete(Unit) }
        .collectList()
        .toFuture()

fun idOf(investigation: String): String = JsonPath.read(investigation, "$.id")
