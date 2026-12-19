package mystery.game.backend.investigation.investigation

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.FIRST_STAGE
import mystery.game.backend.investigation.events.finishIntro
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.investigation.events.startInvestigation
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import mystery.game.backend.shared.withSignedUrlsAsKeys
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import java.util.UUID
import kotlin.test.assertEquals

class SearchEvidencesE2ETest : AbstractE2ETest() {
    @Test
    fun `the lead reads the evidences of the current stage and gets those of the next stage once it is unlocked`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId, "catalogue/requests/create-catalogue-case-with-evidences-on-two-stages.json")
        val investigationId = JsonPath.read<String>(investigation, "$.id")
        val firstStage = FIRST_STAGE
        val leadCookie = registerLead(owner, investigationId)
        finishIntro(client, investigationId, Seat.LEAD, leadCookie)

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/evidences-first-stage.json"),
            withSignedUrlsAsKeys(readEvidences(investigationId, leadCookie)),
            JSONCompareMode.STRICT,
        )

        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/reveal").exchange().expectStatus().isNoContent
        owner.post().uri("/v1/api/investigations/$investigationId/stages/$firstStage/unlock").exchange().expectStatus().isNoContent

        JSONAssert.assertEquals(
            FileLoaderForTest.load("investigation/responses/evidences-both-stages.json"),
            withSignedUrlsAsKeys(readEvidences(investigationId, leadCookie)),
            JSONCompareMode.STRICT,
        )
    }

    private fun readEvidences(
        investigationId: String,
        cookieValue: String,
    ): String =
        client.get().uri("/v1/api/investigations/$investigationId/evidences?seat=lead")
            .cookie(Seat.LEAD.cookieName(investigationId), cookieValue)
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
