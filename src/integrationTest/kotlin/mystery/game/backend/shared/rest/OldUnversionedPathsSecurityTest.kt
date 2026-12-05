package mystery.game.backend.shared.rest

import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.infrastructure.rest.record.RecordInvestigationEventController
import mystery.game.backend.investigation.events.infrastructure.rest.stream.StreamInvestigationEventsController
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommandHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.create.CreateInvestigationController
import mystery.game.backend.investigation.investigation.infrastructure.rest.issueinvite.IssueInviteCodeController
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.investigation.members.infrastructure.rest.MemberExceptionHandler
import mystery.game.backend.investigation.members.infrastructure.rest.registerdetective.RegisterDetectiveController
import mystery.game.backend.investigation.members.infrastructure.rest.registerdisplay.RegisterDisplayController
import mystery.game.backend.investigation.members.infrastructure.rest.remove.RemoveMemberController
import mystery.game.backend.investigation.members.infrastructure.rest.search.SearchMembersController
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQueryHandler
import mystery.game.backend.investigation.phone.infrastructure.rest.PhoneExceptionHandler
import mystery.game.backend.investigation.phone.infrastructure.rest.search.SearchPhoneEntriesController
import org.junit.jupiter.api.Test
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import kotlin.test.assertNotEquals

@WebFluxTest(
    controllers = [
        CreateInvestigationController::class,
        IssueInviteCodeController::class,
        RecordInvestigationEventController::class,
        StreamInvestigationEventsController::class,
        SearchPhoneEntriesController::class,
        RegisterDisplayController::class,
        RegisterDetectiveController::class,
        SearchMembersController::class,
        RemoveMemberController::class,
    ],
)
@Import(
    InvestigationExceptionHandler::class,
    InvestigationEventExceptionHandler::class,
    MemberExceptionHandler::class,
    PhoneExceptionHandler::class,
)
class OldUnversionedPathsSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var createHandler: CreateInvestigationCommandHandler

    @MockitoBean
    private lateinit var issueInviteHandler: IssueInviteCodeCommandHandler

    @MockitoBean
    private lateinit var recordHandler: RecordInvestigationEventsCommandHandler

    @MockitoBean
    private lateinit var searchEventsHandler: SearchInvestigationEventsQueryHandler

    @MockitoBean
    private lateinit var latestHandler: FindLatestSequenceQueryHandler

    @MockitoBean
    private lateinit var promoteHandler: PromoteDueDelayedEventsCommandHandler

    @MockitoBean
    private lateinit var searchSeatsHandler: SearchSeatsQueryHandler

    @MockitoBean
    private lateinit var registerDisplayHandler: RegisterDisplayCommandHandler

    @MockitoBean
    private lateinit var registerDetectiveHandler: RegisterDetectiveCommandHandler

    @MockitoBean
    private lateinit var searchMembersHandler: SearchMembersQueryHandler

    @MockitoBean
    private lateinit var removeMemberHandler: RemoveMemberCommandHandler

    @MockitoBean
    private lateinit var searchPhoneHandler: SearchPhoneEntriesQueryHandler

    @Test
    fun `every old unversioned path is unauthorized without a token`() {
        OLD_ROUTES.forEach { (method, path) ->
            request(method, path).expectStatus().isUnauthorized
        }
    }

    @Test
    fun `the member registrations are open without a token`() {
        OPEN_ROUTES.forEach { (method, path) ->
            val status = request(method, "/v1$path").returnResult(String::class.java).status
            assertNotEquals(HttpStatus.UNAUTHORIZED, status, "$method /v1$path must not require a token")
        }
    }

    @Test
    fun `the other versioned paths require a token`() {
        TOKEN_ROUTES.forEach { (method, path) ->
            request(method, "/v1$path").expectStatus().isUnauthorized
        }
    }

    private fun request(
        method: HttpMethod,
        path: String,
    ) = client.method(method).uri(path)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("{}")
        .exchange()

    private companion object {
        const val INVESTIGATIONS = "/api/investigations"
        const val ID = "$INVESTIGATIONS/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"

        val OPEN_ROUTES =
            listOf(
                HttpMethod.POST to "$INVESTIGATIONS/members/display",
                HttpMethod.POST to "$INVESTIGATIONS/members/detective",
            )

        val TOKEN_ROUTES =
            listOf(
                HttpMethod.POST to INVESTIGATIONS,
                HttpMethod.POST to "$ID/events",
                HttpMethod.POST to "$ID/invite-code",
                HttpMethod.GET to "$ID/members",
                HttpMethod.POST to "$ID/members/lead",
                HttpMethod.DELETE to "$ID/members/$MEMBER_ID",
            )

        val OLD_ROUTES =
            listOf(
                HttpMethod.POST to INVESTIGATIONS,
                HttpMethod.POST to "$ID/events",
                HttpMethod.GET to "$ID/events",
                HttpMethod.GET to "$ID/phone",
                HttpMethod.POST to "$ID/invite-code",
                HttpMethod.GET to "$ID/members",
                HttpMethod.DELETE to "$ID/members/$MEMBER_ID",
                HttpMethod.POST to "$INVESTIGATIONS/members/display",
                HttpMethod.POST to "$INVESTIGATIONS/members/detective",
            )
    }
}
