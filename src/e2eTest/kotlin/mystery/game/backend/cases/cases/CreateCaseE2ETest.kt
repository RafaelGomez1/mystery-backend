package mystery.game.backend.cases.cases

import mystery.game.backend.investigation.members.Seat
import com.jayway.jsonpath.JsonPath
import mystery.game.backend.investigation.events.idOf
import mystery.game.backend.investigation.events.registerLead
import mystery.game.backend.investigation.events.startInvestigation
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCaseFromReference
import mystery.game.backend.shared.createCatalogueCase
import mystery.game.backend.shared.publishCatalogueCase
import mystery.game.backend.shared.loader.FileLoaderForTest
import mystery.game.backend.shared.withSignedUrlsAsKeys
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import java.util.UUID
import kotlin.test.assertEquals

class CreateCaseE2ETest : AbstractE2ETest() {
    @Test
    fun `a client sees only its own cases`() {
        val admin = clientAuthenticatedAsAdmin()
        val catalogueCase = createCatalogueCase(admin)
        val owner = clientAuthenticatedAs(UUID.randomUUID().toString())
        publishCatalogueCase(admin, catalogueCase.id)
        createCaseFromReference(owner, catalogueCase.caseReference)

        val listed =
            clientAuthenticatedAs(UUID.randomUUID().toString()).get().uri("/v1/api/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        assertEquals(0, JsonPath.read<List<Any>>(listed, "$").size)
    }

    @Test
    fun `a seat of an investigation can list the characters of its case with its cookie only`() {
        val ownerId = UUID.randomUUID().toString()
        val owner = clientAuthenticatedAs(ownerId)
        val investigation = startInvestigation(clientAuthenticatedAsAdmin(), owner, ownerId)
        val investigationId = idOf(investigation)
        val caseId = JsonPath.read<String>(investigation, "$.caseId")
        val leadCookie = registerLead(owner, investigationId)

        val characters =
            client.get().uri("/v1/api/cases/$caseId/characters?investigationId=$investigationId&seat=lead")
                .cookie(Seat.LEAD.cookieName(investigationId), leadCookie)
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!

        JSONAssert.assertEquals(FileLoaderForTest.load("cases/responses/characters-listed.json"), withSignedUrlsAsKeys(characters), JSONCompareMode.STRICT)
    }
}
