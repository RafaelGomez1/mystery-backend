package mystery.game.backend.investigation.members.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQuery
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.investigation.members.application.authenticate.AuthenticatedMember
import mystery.game.backend.investigation.members.application.search.SearchMembersQuery
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.domain.exception.MemberException
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.rest.MemberExceptionHandler
import mystery.game.backend.investigation.members.infrastructure.security.MembersSecurityConfiguration
import mystery.game.backend.investigation.members.mother.DetectiveNameMother
import mystery.game.backend.investigation.members.mother.MemberIdMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import java.time.OffsetDateTime

@WebFluxTest(controllers = [SearchMembersController::class])
@Import(MembersSecurityConfiguration::class, MemberExceptionHandler::class)
class SearchMembersControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchMembersQueryHandler

    @MockitoBean
    private lateinit var authenticateHandler: AuthenticateMemberQueryHandler

    @Test
    fun `listing members is answered with 200 and the whole members in order`() =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(QUERY)).thenReturn(listOf(display(), detective()))

            get("display")
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    [
                      {
                        "id": "$DISPLAY_ID",
                        "investigationId": "$INVESTIGATION_ID",
                        "role": "DISPLAY",
                        "name": null,
                        "registeredAt": "2026-11-29T09:00:00Z"
                      },
                      {
                        "id": "$DETECTIVE_ID",
                        "investigationId": "$INVESTIGATION_ID",
                        "role": "DETECTIVE",
                        "name": "Bold Fox",
                        "registeredAt": "2026-11-29T09:30:00Z"
                      }
                    ]
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `listing members of an investigation without members is answered with 200 and an empty list`() =
        runTest {
            stubSeat(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(QUERY)).thenReturn(emptyList())

            get()
                .expectStatus().isOk
                .expectBody().json("[]", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a member failure is answered by the member handler`(scenario: Scenario) =
        runTest {
            stubSeat(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(QUERY)).thenThrow(scenario.exception)

            get()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            stubSeat(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            get()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `listing members without the seat cookie is answered with 401 and the handler is not called`() {
        client.get().uri("$PATH?seat=lead").accept(MediaType.APPLICATION_JSON).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `listing members with a detective seat is answered with 403 and the handler is not called`() =
        runTest {
            stubSeat(MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            get("detective")
                .expectStatus().isForbidden
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(handler)
        }

    private suspend fun stubSeat(member: Member) {
        Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN)))
            .thenReturn(AuthenticatedMember(member, CaseIdMother.of(CASE_ID), UserIdMother.of(USER_ID)))
    }

    private fun get(seat: String = "lead") = client.get().uri("$PATH?seat=$seat").cookie("$COOKIE_PREFIX-$seat", TOKEN).accept(MediaType.APPLICATION_JSON).exchange()

    private fun display() =
        MemberMother.display(
            id = MemberIdMother.of(DISPLAY_ID),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            registeredAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun detective() =
        MemberMother.detective(
            id = MemberIdMother.of(DETECTIVE_ID),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            name = DetectiveNameMother.of("Bold Fox"),
            registeredAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    data class Scenario(
        val exception: MemberException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val DISPLAY_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        private const val DETECTIVE_ID = "8e2a4c91-6b3d-4f50-a7c8-1d9e0b5f3a62"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/members"
        private const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        private const val TOKEN = "seat-token-value"
        private const val COOKIE_PREFIX = "part-$INVESTIGATION_ID"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private val QUERY = SearchMembersQuery(INVESTIGATION_ID, USER_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(
                    InvestigationNotFound(InvestigationIdMother.random()),
                    HttpStatus.NOT_FOUND,
                    "INVESTIGATION_NOT_FOUND",
                    "Investigation not found",
                ),
            )
    }
}
