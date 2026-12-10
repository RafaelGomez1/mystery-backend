package mystery.game.backend.cases.catalogue

import com.jayway.jsonpath.JsonPath
import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.createCatalogueCase
import mystery.game.backend.shared.publishCatalogueCase
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals

class DeleteCatalogueCaseE2ETest : AbstractE2ETest() {
    @Test
    fun `a deleted catalogue case is no longer listed and deleting it again is accepted`() {
        val operator = clientAuthenticatedAs(UUID.randomUUID().toString())
        val case = createCatalogueCase(operator)
        publishCatalogueCase(operator, case.id)
        assertEquals(1, listedWithId(case.id))

        operator.delete().uri("/v1/api/catalogue/cases/${case.id}").exchange().expectStatus().isNoContent

        assertEquals(0, listedWithId(case.id))
        operator.delete().uri("/v1/api/catalogue/cases/${case.id}").exchange().expectStatus().isNoContent
    }

    private fun listedWithId(catalogueCaseId: String): Int {
        val listed =
            clientAuthenticatedAs(UUID.randomUUID().toString()).get().uri("/v1/api/catalogue/cases")
                .exchange()
                .expectStatus().isOk
                .expectBody(String::class.java)
                .returnResult()
                .responseBody!!
        return JsonPath.read<List<String>>(listed, "$[?(@.id == '$catalogueCaseId')].id").size
    }
}
