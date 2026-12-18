package mystery.game.backend.investigation.members.infrastructure.security

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.characters.CharacterView
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQuery
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQueryHandler
import mystery.game.backend.cases.cases.infrastructure.rest.searchcharacters.SearchCharactersController
import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQuery
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQueryHandler
import mystery.game.backend.investigation.board.infrastructure.rest.BoardExceptionHandler
import mystery.game.backend.investigation.board.infrastructure.rest.add.AddBoardNoteController
import mystery.game.backend.investigation.board.infrastructure.rest.search.SearchBoardNotesController
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQuery
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.infrastructure.rest.stream.StreamInvestigationEventsController
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQuery
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQuery
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQueryHandler
import mystery.game.backend.investigation.investigation.application.findculprit.CulpritReveal
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQuery
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQueryHandler
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.WalkthroughTextMother
import mystery.game.backend.investigation.investigation.application.find.InvestigationState
import mystery.game.backend.investigation.investigation.infrastructure.rest.find.FindInvestigationController
import mystery.game.backend.investigation.investigation.infrastructure.rest.findculprit.FindCulpritController
import mystery.game.backend.investigation.investigation.mother.DisclosedChallengeMother
import mystery.game.backend.investigation.investigation.mother.DisclosedStageMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationStateMother
import mystery.game.backend.investigation.members.application.authenticate.AuthenticatedMember
import mystery.game.backend.investigation.members.application.search.SearchMembersQuery
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.infrastructure.rest.MemberExceptionHandler
import mystery.game.backend.investigation.members.infrastructure.rest.search.SearchMembersController
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQuery
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQueryHandler
import mystery.game.backend.investigation.investigation.application.findintro.IntroPhaseView
import mystery.game.backend.investigation.investigation.application.findintro.IntroView
import mystery.game.backend.investigation.investigation.infrastructure.rest.findintro.FindIntroController
import mystery.game.backend.investigation.phone.application.search.PhoneEntriesPage
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQuery
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQueryHandler
import mystery.game.backend.investigation.phone.infrastructure.rest.PhoneExceptionHandler
import mystery.game.backend.investigation.phone.infrastructure.rest.search.SearchPhoneEntriesController
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.test.assertEquals

@WebFluxTest(
    controllers =
        [
            StreamInvestigationEventsController::class,
            SearchMembersController::class,
            SearchPhoneEntriesController::class,
            FindIntroController::class,
            SearchCharactersController::class,
            SearchBoardNotesController::class,
            AddBoardNoteController::class,
            FindInvestigationController::class,
            FindCulpritController::class,
        ],
)
@Import(
    MembersSecurityConfiguration::class,
    InvestigationEventExceptionHandler::class,
    MemberExceptionHandler::class,
    PhoneExceptionHandler::class,
    BoardExceptionHandler::class,
)
class ParticipantSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var authenticateHandler: AuthenticateMemberQueryHandler

    @MockitoBean
    private lateinit var searchEventsHandler: SearchInvestigationEventsQueryHandler

    @MockitoBean
    private lateinit var latestHandler: FindLatestSequenceQueryHandler

    @MockitoBean
    private lateinit var promoteHandler: PromoteDueDelayedEventsCommandHandler

    @MockitoBean
    private lateinit var searchSeatsHandler: SearchSeatsQueryHandler

    @MockitoBean
    private lateinit var searchMembersHandler: SearchMembersQueryHandler

    @MockitoBean
    private lateinit var searchPhoneHandler: SearchPhoneEntriesQueryHandler

    @MockitoBean
    private lateinit var findIntroHandler: FindIntroQueryHandler

    @MockitoBean
    private lateinit var searchCharactersHandler: SearchCharactersQueryHandler

    @MockitoBean
    private lateinit var searchBoardHandler: SearchBoardNotesQueryHandler

    @MockitoBean
    private lateinit var addNoteHandler: AddNoteCommandHandler

    @MockitoBean
    private lateinit var findInvestigationHandler: FindInvestigationQueryHandler

    @MockitoBean
    private lateinit var findCulpritHandler: FindCulpritQueryHandler

    @Test
    fun `a valid seat cookie of the investigation reaches the stream as the lead and sees every audience`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            stubEvents()

            val event = firstEvent(stream(cookie = LEAD_COOKIE to TOKEN))

            assertEquals("1", event.id())
        }

    @Test
    fun `the role of the seat, never the request, decides which events a detective sees`() =
        runTest {
            stubAuthentication(MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            stubEvents()

            val event = firstEvent(stream(cookie = DETECTIVE_COOKIE to TOKEN))

            assertEquals("2", event.id())
        }

    @Test
    fun `a request without the seat cookie is unauthorized`() {
        stream(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchEventsHandler, latestHandler)
    }

    @Test
    fun `the seat cookie of another investigation is not used`() {
        stream(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchEventsHandler, latestHandler)
    }

    @Test
    fun `the cookie without the investigation in its name is not used`() {
        stream(cookie = "part" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchEventsHandler, latestHandler)
    }

    @Test
    fun `a token of a seat of another investigation is unauthorized`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(OTHER_INVESTIGATION_ID)))

            stream(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchEventsHandler, latestHandler)
        }

    @Test
    fun `an unknown token is unauthorized`() =
        runTest {
            Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN))).thenReturn(null)

            stream(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchEventsHandler, latestHandler)
        }

    @Test
    fun `a failure while checking the seat is answered with 500 and the shared error body`() =
        runTest {
            Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN))).thenThrow(IllegalStateException("database down"))

            stream(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "INTERNAL_SERVER_ERROR", "error": "Unexpected error"}""",
                    JsonCompareMode.STRICT,
                )

            Mockito.verifyNoInteractions(searchEventsHandler, latestHandler)
        }

    @Test
    fun `an uppercase investigation id in the path finds the seat by its canonical cookie name`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            stubEvents(INVESTIGATION_ID)

            val response =
                client.get().uri("/v1/api/investigations/${INVESTIGATION_ID.uppercase()}/events?seat=lead").accept(MediaType.TEXT_EVENT_STREAM)
                    .cookie(LEAD_COOKIE, TOKEN)
                    .exchange()

            assertEquals("1", firstEvent(response).id())
        }

    @Test
    fun `a head request without the seat cookie is unauthorized`() {
        client.head().uri(EVENTS_PATH).exchange()
            .expectStatus().isUnauthorized
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")

        Mockito.verifyNoInteractions(authenticateHandler, searchEventsHandler, latestHandler)
    }

    @Test
    fun `a bearer token alone does not open the stream`() {
        client.get().uri("$EVENTS_PATH?seat=lead").accept(MediaType.TEXT_EVENT_STREAM)
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchEventsHandler, latestHandler)
    }

    @Test
    fun `a valid seat cookie of the investigation reaches the phone as the display`() =
        runTest {
            Mockito.`when`(searchPhoneHandler.handle(SearchPhoneEntriesQuery(INVESTIGATION_ID, CASE_ID, OWNER_ID, 0, 100))).thenReturn(PhoneEntriesPage(emptyList(), emptyMap()))
            stubAuthentication(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            phone(cookie = DISPLAY_COOKIE to TOKEN)
                .expectStatus().isOk
                .expectBody().json("""{"entries": []}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a lead seat and a detective seat are forbidden to read the phone with the shared error body`() =
        runTest {
            listOf(
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                phone(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isForbidden
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody().json(
                        """{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""",
                        JsonCompareMode.STRICT,
                    )
            }

            Mockito.verifyNoInteractions(searchPhoneHandler)
        }

    @Test
    fun `a valid seat cookie of the investigation reads the intro as the display`() =
        runTest {
            Mockito.`when`(findIntroHandler.handle(FindIntroQuery(INVESTIGATION_ID, OWNER_ID))).thenReturn(IntroView(IntroPhaseView.NOT_STARTED, null))
            stubAuthentication(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            intro(cookie = DISPLAY_COOKIE to TOKEN)
                .expectStatus().isOk
                .expectBody().json("""{"phase": "NOT_STARTED"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a lead seat and a detective seat are forbidden to read the intro`() =
        runTest {
            listOf(
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                intro(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isForbidden
                    .expectBody().json(
                        """{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""",
                        JsonCompareMode.STRICT,
                    )
            }

            Mockito.verifyNoInteractions(findIntroHandler)
        }

    @Test
    fun `an intro request without the seat cookie is unauthorized`() {
        intro(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findIntroHandler)
    }

    @Test
    fun `a phone request without the seat cookie is unauthorized`() {
        phone(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the phone`() {
        phone(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `the cookie without the investigation in its name does not open the phone`() {
        phone(cookie = "part" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `a token of a seat of another investigation does not open the phone`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(OTHER_INVESTIGATION_ID)))

            phone(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchPhoneHandler)
        }

    @Test
    fun `a head request to the phone without the seat cookie is unauthorized`() {
        client.head().uri(PHONE_PATH).exchange()
            .expectStatus().isUnauthorized
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `a bearer token alone does not open the phone`() {
        client.get().uri("$PHONE_PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `the phone reads the cookie of the investigation in an uppercase path`() =
        runTest {
            stubAuthentication(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(searchPhoneHandler.handle(SearchPhoneEntriesQuery(INVESTIGATION_ID, CASE_ID, OWNER_ID, 0, 100))).thenReturn(PhoneEntriesPage(emptyList(), emptyMap()))

            client.get().uri("/v1/api/investigations/${INVESTIGATION_ID.uppercase()}/phone?seat=display")
                .cookie(DISPLAY_COOKIE, TOKEN)
                .exchange()
                .expectStatus().isOk
        }

    @Test
    fun `a failure while checking the seat of the phone is answered with 500 and the shared error body`() =
        runTest {
            Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN))).thenThrow(IllegalStateException("database down"))

            phone(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "INTERNAL_SERVER_ERROR", "error": "Unexpected error"}""",
                    JsonCompareMode.STRICT,
                )

            Mockito.verifyNoInteractions(searchPhoneHandler)
        }

    @Test
    fun `the seat cookie does not open other paths below the phone or a write to it`() {
        listOf("$PHONE_PATH/extra", "$PHONE_PATH/entries").forEach { path ->
            client.get().uri(path).cookie(LEAD_COOKIE, TOKEN).exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        }
        client.post().uri(PHONE_PATH).cookie(LEAD_COOKIE, TOKEN).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchPhoneHandler)
    }

    @Test
    fun `the seat cookie alone does not open the other paths of the investigation`() {
        client.delete().uri("/v1/api/investigations/$INVESTIGATION_ID/members/$MEMBER_ID")
            .cookie(LEAD_COOKIE, TOKEN)
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
    }

    @Test
    fun `the display seat and the lead seat list the members`() =
        runTest {
            Mockito.`when`(searchMembersHandler.handle(SearchMembersQuery(INVESTIGATION_ID, OWNER_ID))).thenReturn(emptyList())

            listOf(
                MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                members(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isOk
                    .expectBody().json("[]", JsonCompareMode.STRICT)
            }
        }

    @Test
    fun `a detective seat is forbidden to list the members with the shared error body`() =
        runTest {
            stubAuthentication(MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            members(cookie = DETECTIVE_COOKIE to TOKEN)
                .expectStatus().isForbidden
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""",
                    JsonCompareMode.STRICT,
                )

            Mockito.verifyNoInteractions(searchMembersHandler)
        }

    @Test
    fun `a members request without the seat cookie is unauthorized`() {
        members(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the members`() {
        members(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
    }

    @Test
    fun `a bearer token alone does not open the members`() {
        client.get().uri("$MEMBERS_PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
    }

    @Test
    fun `a valid seat cookie reaches the characters of the case as the lead, the display and a detective`() =
        runTest {
            Mockito.`when`(searchCharactersHandler.handle(CHARACTERS_QUERY)).thenReturn(listOf(CharacterView("ada", "Ada", "https://placeholder.test/ada.png")))
            listOf(
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                characters(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isOk
                    .expectBody().json(
                        """[{"id": "ada", "name": "Ada", "imageUrl": "https://placeholder.test/ada.png"}]""",
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `a characters request without the seat cookie is unauthorized`() {
        characters(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchCharactersHandler)
    }

    @Test
    fun `a characters request that does not name the investigation is unauthorized even with a seat cookie`() {
        listOf(CHARACTERS_PATH, "$CHARACTERS_PATH?investigationId=", "$CHARACTERS_PATH?investigationId=not-a-uuid").forEach { uri ->
            client.get().uri(uri).cookie(LEAD_COOKIE, TOKEN).exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        }

        Mockito.verifyNoInteractions(authenticateHandler, searchCharactersHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the characters`() {
        characters(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchCharactersHandler)
    }

    @Test
    fun `a token of a seat of another investigation does not open the characters`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(OTHER_INVESTIGATION_ID)))

            characters(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchCharactersHandler)
        }

    @Test
    fun `a bearer token alone does not open the characters`() {
        client.get().uri("$CHARACTERS_URI&seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchCharactersHandler)
    }

    @Test
    fun `the seat cookie does not open other paths below the cases`() {
        client.get().uri("/v1/api/cases").cookie(LEAD_COOKIE, TOKEN).exchange().expectStatus().isUnauthorized
        client.get().uri("/v1/api/cases/$CASE_ID/characters/extra?investigationId=$INVESTIGATION_ID").cookie(LEAD_COOKIE, TOKEN).exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(authenticateHandler, searchCharactersHandler)
    }

    @Test
    fun `the display seat and the lead seat read the board`() =
        runTest {
            Mockito.`when`(searchBoardHandler.handle(SearchBoardNotesQuery(INVESTIGATION_ID)))
                .thenReturn(BoardMother.open(InvestigationIdMother.of(INVESTIGATION_ID)))

            listOf(
                MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                board(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isOk
                    .expectBody().json("""{"generalNotes": [], "characterNotes": []}""", JsonCompareMode.STRICT)
            }
        }

    @Test
    fun `a detective seat is forbidden to read the board with the shared error body`() =
        runTest {
            stubAuthentication(MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            board(cookie = DETECTIVE_COOKIE to TOKEN)
                .expectStatus().isForbidden
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""",
                    JsonCompareMode.STRICT,
                )

            Mockito.verifyNoInteractions(searchBoardHandler)
        }

    @Test
    fun `a board request without the seat cookie is unauthorized`() {
        board(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchBoardHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the board`() {
        board(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchBoardHandler)
    }

    @Test
    fun `a bearer token alone does not open the board`() {
        client.get().uri("$BOARD_PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, searchBoardHandler)
    }

    @Test
    fun `a failure while checking the seat of the board is answered with 500 and the shared error body`() =
        runTest {
            Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN))).thenThrow(IllegalStateException("database down"))

            board(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "INTERNAL_SERVER_ERROR", "error": "Unexpected error"}""",
                    JsonCompareMode.STRICT,
                )

            Mockito.verifyNoInteractions(searchBoardHandler)
        }

    @Test
    fun `the seat cookie without a bearer token does not write to the board`() {
        client.post().uri(BOARD_NOTES_PATH)
            .cookie(LEAD_COOKIE, TOKEN)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"noteId": "5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68", "text": "A note"}""")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        client.patch().uri("$BOARD_NOTES_PATH/5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68").cookie(LEAD_COOKIE, TOKEN)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"text": "A note"}""")
            .exchange()
            .expectStatus().isUnauthorized
        client.delete().uri("$BOARD_NOTES_PATH/5b0e2c7a-91d4-4f6b-8a3e-7c1d9e4f2a68").cookie(LEAD_COOKIE, TOKEN).exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(authenticateHandler, addNoteHandler)
    }

    @Test
    fun `every seat reads the culprit`() =
        runTest {
            Mockito.`when`(findCulpritHandler.handle(FindCulpritQuery(INVESTIGATION_ID, OWNER_ID)))
                .thenReturn(CulpritReveal(CharacterOutlineMother.random(), WalkthroughTextMother.random()))

            listOf(
                MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                culprit(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isOk
                    .expectBody().jsonPath("$.culprit.id").isNotEmpty
            }
        }

    @Test
    fun `a culprit request without the seat cookie is unauthorized`() {
        culprit(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findCulpritHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the culprit`() {
        culprit(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findCulpritHandler)
    }

    @Test
    fun `a bearer token alone does not open the culprit`() {
        client.get().uri("$CULPRIT_PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findCulpritHandler)
    }

    @Test
    fun `a valid seat cookie reads the investigation as the lead, the display and a detective`() =
        runTest {
            Mockito.`when`(findInvestigationHandler.handle(FindInvestigationQuery(INVESTIGATION_ID, OWNER_ID))).thenReturn(investigationState())
            listOf(
                MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
                MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)),
            ).forEach { member ->
                stubAuthentication(member)

                investigation(cookie = cookieOf(member) to TOKEN)
                    .expectStatus().isOk
                    .expectBody().jsonPath("$.id").isEqualTo(INVESTIGATION_ID)
            }
        }

    @Test
    fun `an investigation request without the seat cookie is unauthorized`() {
        investigation(cookie = null).expectStatus().isUnauthorized.expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findInvestigationHandler)
    }

    @Test
    fun `the seat cookie of another investigation does not open the investigation`() {
        investigation(cookie = "part-$OTHER_INVESTIGATION_ID-lead" to TOKEN)
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findInvestigationHandler)
    }

    @Test
    fun `an unknown token does not open the investigation`() =
        runTest {
            Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN))).thenReturn(null)

            investigation(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(findInvestigationHandler)
        }

    @Test
    fun `a token of a seat of another investigation does not open the investigation`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(OTHER_INVESTIGATION_ID)))

            investigation(cookie = LEAD_COOKIE to TOKEN)
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(findInvestigationHandler)
        }

    @Test
    fun `a bearer token alone does not open the investigation`() {
        client.get().uri("$INVESTIGATION_PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, findInvestigationHandler)
    }

    private fun investigation(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$INVESTIGATION_PATH?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun investigationState(): InvestigationState =
        InvestigationStateMother.random(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            hintsUsed = HintCountMother.of(0),
            stage =
                DisclosedStageMother.culpritSelection(
                    id = StageIdMother.of("accusation"),
                    number = StageNumberMother.of(1),
                    challenge = DisclosedChallengeMother.culpritSelection(WalkthroughTextMother.random()),
                ),
            totalStages = 1,
        )

    private fun members(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$MEMBERS_PATH?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun culprit(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$CULPRIT_PATH?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun board(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$BOARD_PATH?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun characters(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$CHARACTERS_URI&seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    @Test
    fun `a request without the seat parameter is unauthorized even with every cookie`() {
        listOf(INVESTIGATION_PATH, EVENTS_PATH, PHONE_PATH, "$INVESTIGATION_PATH/evidences", CULPRIT_PATH, BOARD_PATH, MEMBERS_PATH, CHARACTERS_URI).forEach { uri ->
            client.get().uri(uri)
                .cookies { jar -> allCookies(jar) }
                .exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        }

        Mockito.verifyNoInteractions(authenticateHandler)
    }

    @Test
    fun `a seat parameter that is not a role is unauthorized`() {
        listOf("", "admin", "LEAD", "lead,display").forEach { seat ->
            client.get().uri("$MEMBERS_PATH?seat=$seat")
                .cookies { jar -> allCookies(jar) }
                .exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        }

        Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
    }

    @Test
    fun `only the cookie of the requested seat is read and the other roles cookies are ignored`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            client.get().uri("$MEMBERS_PATH?seat=display")
                .cookie(LEAD_COOKIE, TOKEN)
                .cookie(DETECTIVE_COOKIE, TOKEN)
                .exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(authenticateHandler, searchMembersHandler)
        }

    @Test
    fun `a token whose seat has another role than the requested one is unauthorized`() =
        runTest {
            stubAuthentication(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            client.get().uri("$MEMBERS_PATH?seat=display")
                .cookie(DISPLAY_COOKIE, TOKEN)
                .exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchMembersHandler)
        }

    @Test
    fun `one client holding the three seat cookies is served as the seat it asks for`() =
        runTest {
            val lead = MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID))
            val display = MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID))
            val detective = MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID))
            listOf(lead to "lead-token", display to "display-token", detective to "detective-token").forEach { (member, token) ->
                Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(token)))
                    .thenReturn(AuthenticatedMember(member, CaseIdMother.of(CASE_ID), UserIdMother.of(OWNER_ID)))
            }
            Mockito.`when`(searchMembersHandler.handle(SearchMembersQuery(INVESTIGATION_ID, OWNER_ID))).thenReturn(emptyList())
            val seats = { jar: org.springframework.util.MultiValueMap<String, String> ->
                jar.add(LEAD_COOKIE, "lead-token")
                jar.add(DISPLAY_COOKIE, "display-token")
                jar.add(DETECTIVE_COOKIE, "detective-token")
            }

            listOf("lead", "display").forEach { seat ->
                client.get().uri("$MEMBERS_PATH?seat=$seat").cookies(seats).exchange().expectStatus().isOk
            }
            client.get().uri("$MEMBERS_PATH?seat=detective").cookies(seats).exchange().expectStatus().isForbidden
            client.get().uri("$PHONE_PATH?seat=lead").cookies(seats).exchange().expectStatus().isForbidden
        }

    private fun allCookies(jar: org.springframework.util.MultiValueMap<String, String>) {
        jar.add(LEAD_COOKIE, TOKEN)
        jar.add(DISPLAY_COOKIE, TOKEN)
        jar.add(DETECTIVE_COOKIE, TOKEN)
    }

    private fun seatOf(cookie: Pair<String, String>?): String =
        listOf("lead", "display", "detective").firstOrNull { cookie?.first?.endsWith("-$it") == true } ?: "lead"

    private fun cookieOf(member: Member): String =
        when (member.role) {
            MemberRole.Lead -> LEAD_COOKIE
            MemberRole.Display -> DISPLAY_COOKIE
            is MemberRole.Detective -> DETECTIVE_COOKIE
        }

    private suspend fun stubAuthentication(member: Member) {
        Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN)))
            .thenReturn(AuthenticatedMember(member, CaseIdMother.of(CASE_ID), UserIdMother.of(OWNER_ID)))
    }

    private suspend fun stubEvents(requestedId: String = INVESTIGATION_ID) {
        Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(requestedId))).thenReturn(LastSeenSequenceMother.of(0))
        Mockito.`when`(searchEventsHandler.handle(SearchInvestigationEventsQuery(requestedId, 0, 100)))
            .thenReturn(listOf(revealed(1), unlocked(2)))
        Mockito.`when`(searchEventsHandler.handle(SearchInvestigationEventsQuery(requestedId, 2, 100))).thenReturn(emptyList())
    }

    private fun phone(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$PHONE_PATH?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun intro(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("/v1/api/investigations/$INVESTIGATION_ID/intro?seat=${seatOf(cookie)}")
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun stream(cookie: Pair<String, String>?): WebTestClient.ResponseSpec =
        client.get().uri("$EVENTS_PATH?seat=${seatOf(cookie)}").accept(MediaType.TEXT_EVENT_STREAM)
            .cookies { jar -> cookie?.let { (name, value) -> jar.add(name, value) } }
            .exchange()

    private fun firstEvent(response: WebTestClient.ResponseSpec): ServerSentEvent<String> =
        response.expectStatus().isOk
            .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
            .responseBody
            .filter { it.data() != null }
            .next()
            .block(Duration.ofSeconds(10))!!

    private fun unlocked(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("2")),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun revealed(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), StagePosition.Last),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    private companion object {
        const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val OTHER_INVESTIGATION_ID = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92"
        const val INVESTIGATION_PATH = "/v1/api/investigations/$INVESTIGATION_ID"
        const val EVENTS_PATH = "/v1/api/investigations/$INVESTIGATION_ID/events"
        const val PHONE_PATH = "/v1/api/investigations/$INVESTIGATION_ID/phone"
        const val MEMBERS_PATH = "/v1/api/investigations/$INVESTIGATION_ID/members"
        const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        const val CULPRIT_PATH = "/v1/api/investigations/$INVESTIGATION_ID/culprit"
        const val BOARD_PATH = "/v1/api/investigations/$INVESTIGATION_ID/board"
        const val BOARD_NOTES_PATH = "$BOARD_PATH/notes"
        const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val CHARACTERS_PATH = "/v1/api/cases/$CASE_ID/characters"
        const val CHARACTERS_URI = "$CHARACTERS_PATH?investigationId=$INVESTIGATION_ID"
        val CHARACTERS_QUERY = SearchCharactersQuery(caseId = CASE_ID, seatCaseId = CASE_ID, ownerId = OWNER_ID)
        const val LEAD_COOKIE = "part-$INVESTIGATION_ID-lead"
        const val DISPLAY_COOKIE = "part-$INVESTIGATION_ID-display"
        const val DETECTIVE_COOKIE = "part-$INVESTIGATION_ID-detective"
        const val TOKEN = "seat-token-value"
        const val UNAUTHORIZED_JSON = """{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}"""
    }
}
