package mystery.game.backend.investigation.members.infrastructure.rest

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommand
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.infrastructure.rest.registerdetective.RegisterDetectiveController
import mystery.game.backend.investigation.members.infrastructure.rest.registerdisplay.RegisterDisplayController
import mystery.game.backend.investigation.members.infrastructure.rest.registerlead.RegisterLeadController
import mystery.game.backend.investigation.members.infrastructure.rest.remove.RemoveMemberController
import mystery.game.backend.investigation.members.infrastructure.rest.search.SearchMembersController
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean

@WebFluxTest(
    controllers = [
        RegisterDisplayController::class,
        RegisterDetectiveController::class,
        RegisterLeadController::class,
        SearchMembersController::class,
        RemoveMemberController::class,
    ],
)
@Import(MemberExceptionHandler::class)
class MembersSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var registerDisplayHandler: RegisterDisplayCommandHandler

    @MockitoBean
    private lateinit var registerDetectiveHandler: RegisterDetectiveCommandHandler

    @MockitoBean
    private lateinit var registerLeadHandler: RegisterLeadCommandHandler

    @MockitoBean
    private lateinit var searchHandler: SearchMembersQueryHandler

    @MockitoBean
    private lateinit var removeHandler: RemoveMemberCommandHandler

    @Test
    fun `registering a display needs no token`() =
        runTest {
            Mockito.`when`(registerDisplayHandler.handle(RegisterDisplayCommand(INVESTIGATION_ID, "04817352"))).thenReturn(MemberRegistration.Created(MemberMother.display(), MemberTokenMother.random()))

            client.post().uri("$MEMBERS_PATH/display")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""{"displayCode": "04817352"}""")
                .exchange()
                .expectStatus().isCreated
        }

    @Test
    fun `registering a detective needs no token`() =
        runTest {
            Mockito.`when`(registerDetectiveHandler.handle(RegisterDetectiveCommand(INVESTIGATION_ID, "payload.signature")))
                .thenReturn(MemberRegistration.Created(MemberMother.detective(), MemberTokenMother.random()))

            client.post().uri("$MEMBERS_PATH/detective")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""{"inviteCode": "payload.signature"}""")
                .exchange()
                .expectStatus().isCreated
        }

    @Test
    fun `registering the lead without a token is unauthorized`() {
        client.post().uri("$MEMBERS_PATH/lead").exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(registerLeadHandler)
    }

    @Test
    fun `the old unversioned registration paths are unauthorized without a token`() {
        client.post().uri("/api/investigations/$INVESTIGATION_ID/members/display")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"displayCode": "04817352"}""")
            .exchange()
            .expectStatus().isUnauthorized
        client.post().uri("/api/investigations/$INVESTIGATION_ID/members/detective")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"inviteCode": "payload.signature"}""")
            .exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(registerDisplayHandler, registerDetectiveHandler)
    }

    @Test
    fun `listing members without a token is unauthorized`() {
        client.get().uri(MEMBERS_PATH).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(searchHandler)
    }

    @Test
    fun `removing a member without a token is unauthorized`() {
        client.delete().uri("$MEMBERS_PATH/3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01").exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(removeHandler)
    }

    private companion object {
        const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val MEMBERS_PATH = "/v1/api/investigations/$INVESTIGATION_ID/members"
    }
}
