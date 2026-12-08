package mystery.game.backend.investigation.members.infrastructure.rest.registerlead

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommand
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.domain.exception.MemberException
import mystery.game.backend.investigation.members.infrastructure.rest.MemberExceptionHandler
import mystery.game.backend.investigation.members.mother.MemberIdMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime

@WebFluxTest(controllers = [RegisterLeadController::class])
@Import(MemberExceptionHandler::class)
class RegisterLeadControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterLeadCommandHandler

    @Test
    fun `registering the lead is answered with 201, the whole member and the part cookie`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE))
                .thenReturn(MemberRegistration.Created(lead(), MemberTokenMother.of(TOKEN)))

            post()
                .expectStatus().isCreated
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(LEAD_JSON, JsonCompareMode.STRICT)
                .returnResult()
                .let { assertPartCookie(it.responseHeaders[HttpHeaders.SET_COOKIE], INVESTIGATION_ID, "lead", TOKEN) }
        }

    @Test
    fun `the part cookie of the request is forwarded and an existing lead is answered with 200 and no new cookie`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITH_COOKIE)).thenReturn(MemberRegistration.Existing(lead()))

            post(EXISTING_TOKEN)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectHeader().doesNotExist(HttpHeaders.SET_COOKIE)
                .expectBody().json(LEAD_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `a request cookie that is not accepted is replaced by a new lead with 201 and a new cookie`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITH_COOKIE))
                .thenReturn(MemberRegistration.Created(lead(), MemberTokenMother.of(TOKEN)))

            post(EXISTING_TOKEN)
                .expectStatus().isCreated
                .expectBody().json(LEAD_JSON, JsonCompareMode.STRICT)
                .returnResult()
                .let { assertPartCookie(it.responseHeaders[HttpHeaders.SET_COOKIE], INVESTIGATION_ID, "lead", TOKEN) }
        }

    @Test
    fun `the cookie of another investigation is not forwarded`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE))
                .thenReturn(MemberRegistration.Created(lead(), MemberTokenMother.of(TOKEN)))

            post(EXISTING_TOKEN, cookieName = "part-$OTHER_INVESTIGATION_ID-lead")
                .expectStatus().isCreated
                .returnResult(String::class.java)
                .let { assertPartCookie(it.responseHeaders[HttpHeaders.SET_COOKIE], INVESTIGATION_ID, "lead", TOKEN) }
        }

    @Test
    fun `the cookie without the role in its name is not forwarded`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE))
                .thenReturn(MemberRegistration.Created(lead(), MemberTokenMother.of(TOKEN)))

            post(EXISTING_TOKEN, cookieName = "part-$INVESTIGATION_ID").expectStatus().isCreated
            post(EXISTING_TOKEN, cookieName = "part").expectStatus().isCreated
        }

    @Test
    fun `the cookie of another role of the investigation is not forwarded`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE))
                .thenReturn(MemberRegistration.Created(lead(), MemberTokenMother.of(TOKEN)))

            post(EXISTING_TOKEN, cookieName = "part-$INVESTIGATION_ID-display").expectStatus().isCreated
            post(EXISTING_TOKEN, cookieName = "part-$INVESTIGATION_ID-detective").expectStatus().isCreated
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a member failure is answered by the member handler and sets no cookie`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE)).thenThrow(scenario.exception)

            post()
                .expectStatus().isEqualTo(scenario.status)
                .expectHeader().doesNotExist(HttpHeaders.SET_COOKIE)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND_WITHOUT_COOKIE)).thenThrow(IllegalStateException("database down"))

            post()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `registering the lead without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `registering the lead without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID)).post().uri(PATH).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post(
        cookie: String? = null,
        cookieName: String = "part-$INVESTIGATION_ID-lead",
    ): WebTestClient.ResponseSpec =
        client.mutateWith(jwtWithScopes(USER_ID, "members:register-lead")).post().uri(PATH)
            .cookies { jar -> cookie?.let { jar.add(cookieName, it) } }
            .exchange()

    private fun lead() =
        MemberMother.lead(
            id = MemberIdMother.of(MEMBER_ID),
            investigationId = InvestigationIdMother.of(INVESTIGATION_ID),
            registeredAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    data class Scenario(
        val exception: MemberException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val OTHER_INVESTIGATION_ID = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val TOKEN = "lead-token-value"
        private const val EXISTING_TOKEN = "existing-lead-token"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/members/lead"
        private val COMMAND_WITHOUT_COOKIE = RegisterLeadCommand(INVESTIGATION_ID, USER_ID, null)
        private val COMMAND_WITH_COOKIE = RegisterLeadCommand(INVESTIGATION_ID, USER_ID, EXISTING_TOKEN)
        private const val LEAD_JSON = """
            {
              "id": "$MEMBER_ID",
              "investigationId": "$INVESTIGATION_ID",
              "role": "LEAD",
              "name": null,
              "registeredAt": "2026-11-29T09:30:00Z"
            }
        """

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId(INVESTIGATION_ID), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidUserId(USER_ID), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(
                    InvestigationNotFound(InvestigationIdMother.of(INVESTIGATION_ID)),
                    HttpStatus.NOT_FOUND,
                    "INVESTIGATION_NOT_FOUND",
                    "Investigation not found",
                ),
                Scenario(
                    InvestigationNotActive(InvestigationIdMother.of(INVESTIGATION_ID)),
                    HttpStatus.CONFLICT,
                    "INVESTIGATION_NOT_ACTIVE",
                    "Investigation is not active",
                ),
            )
    }
}
