package mystery.game.backend.investigation.investigation.infrastructure.rest.create

import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean

@WebFluxTest(controllers = [CreateInvestigationController::class])
@Import(InvestigationExceptionHandler::class)
class CreateInvestigationSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: CreateInvestigationCommandHandler

    @Test
    fun `creating an investigation without a token is unauthorized`() {
        client.post().uri("/v1/api/investigations")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"caseId": "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"}""")
            .exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `the old unversioned path is unauthorized without a token`() {
        client.post().uri("/api/investigations")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"caseId": "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"}""")
            .exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }
}
