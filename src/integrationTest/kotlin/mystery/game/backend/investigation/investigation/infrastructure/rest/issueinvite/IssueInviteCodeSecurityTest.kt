package mystery.game.backend.investigation.investigation.infrastructure.rest.issueinvite

import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommandHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean

@WebFluxTest(controllers = [IssueInviteCodeController::class])
@Import(InvestigationExceptionHandler::class)
@TestPropertySource(properties = ["mystery.security.open-investigation-members=false"])
class IssueInviteCodeSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: IssueInviteCodeCommandHandler

    @Test
    fun `issuing an invite code without a token is unauthorized when the open property is off`() {
        client.post().uri("/v1/api/investigations/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/invite-code").exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `the old unversioned invite code path is unauthorized without a token`() {
        client.post().uri("/api/investigations/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/invite-code").exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }
}
