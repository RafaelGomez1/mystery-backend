package mystery.game.backend.investigation.investigation.infrastructure.rest.finishintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommand
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommandHandler
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQuery
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.investigation.members.application.authenticate.AuthenticatedMember
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.security.MembersSecurityConfiguration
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
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient

@WebFluxTest(controllers = [FinishIntroController::class])
@Import(MembersSecurityConfiguration::class, InvestigationExceptionHandler::class)
class FinishIntroControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: FinishIntroCommandHandler

    @MockitoBean
    private lateinit var authenticateHandler: AuthenticateMemberQueryHandler

    @Test
    fun `the display seat finishes the intro with 204 and no body, the command coming from the seat`() =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            finish("display", DISPLAY_COOKIE)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
        }

    @Test
    fun `the lead seat finishes the intro with 204`() =
        runTest {
            stubSeat(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            finish("lead", LEAD_COOKIE)
                .expectStatus().isNoContent
                .expectBody().isEmpty

            Mockito.verify(handler).handle(COMMAND)
        }

    @Test
    fun `a detective seat is answered with 403 and the handler is not called`() =
        runTest {
            stubSeat(MemberMother.detective(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            finish("detective", DETECTIVE_COOKIE)
                .expectStatus().isForbidden
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(errorJson("FORBIDDEN", "Forbidden"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(handler)
        }

    @Test
    fun `a request without the seat cookie is answered with 401 and the handler is not called`() {
        finish("display", null)
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, handler)
    }

    @Test
    fun `the seat cookie of another investigation is answered with 401`() {
        client.post().uri("$PATH?seat=display").cookie("part-$OTHER_INVESTIGATION_ID-display", TOKEN).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, handler)
    }

    @Test
    fun `a token of a seat of another investigation is answered with 401`() =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(OTHER_INVESTIGATION_ID)))

            finish("display", DISPLAY_COOKIE)
                .expectStatus().isUnauthorized
                .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(handler)
        }

    @Test
    fun `a token of a seat of another role than the requested one is answered with 401`() =
        runTest {
            stubSeat(MemberMother.lead(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            finish("display", DISPLAY_COOKIE)
                .expectStatus().isUnauthorized
                .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(handler)
        }

    @Test
    fun `a request without the seat parameter is answered with 401`() {
        client.post().uri(PATH).cookie(DISPLAY_COOKIE, TOKEN).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, handler)
    }

    @Test
    fun `a bearer token alone does not finish the intro`() {
        client.post().uri("$PATH?seat=lead")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token")
            .exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(authenticateHandler, handler)
    }

    @Test
    fun `a cross-site style request without the cookie is answered with 401 and the handler is not called`() {
        client.post().uri("$PATH?seat=display")
            .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
            .exchange()
            .expectBody().consumeWith { println("DEBUGBODY " + it.status + " " + it.responseHeaders + " " + String(it.responseBody ?: ByteArray(0))) }
            .returnResult().let { }
        client.mutate().baseUrl("http://api.example.test").build().post().uri("$PATH?seat=display")
            .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
            .exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(authenticateHandler, handler)
    }

    @Test
    fun `a request from an origin that is not allowed is rejected by CORS even with a valid seat cookie`() =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))

            client.mutate().baseUrl("http://api.example.test").build().post().uri("$PATH?seat=display")
                .header(HttpHeaders.ORIGIN, "https://evil.example")
                .cookie(DISPLAY_COOKIE, TOKEN)
                .exchange()
                .expectStatus().isForbidden

            Mockito.verifyNoInteractions(handler)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            finish("display", DISPLAY_COOKIE)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            stubSeat(MemberMother.display(investigationId = InvestigationIdMother.of(INVESTIGATION_ID)))
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            finish("display", DISPLAY_COOKIE)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private suspend fun stubSeat(member: Member) {
        Mockito.`when`(authenticateHandler.handle(AuthenticateMemberQuery(TOKEN)))
            .thenReturn(AuthenticatedMember(member, CaseIdMother.of(CASE_ID), UserIdMother.of(OWNER_ID)))
    }

    private fun finish(
        seat: String,
        cookie: String?,
    ): WebTestClient.ResponseSpec =
        client.post().uri("$PATH?seat=$seat")
            .cookies { jar -> cookie?.let { jar.add(it, TOKEN) } }
            .exchange()

    data class Scenario(
        val exception: mystery.game.backend.investigation.investigation.domain.exception.InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val OTHER_INVESTIGATION_ID = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92"
        private const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        private const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/intro/finish"
        private const val TOKEN = "seat-token-value"
        private const val ALLOWED_ORIGIN = "http://allowed.example.test"
        private const val LEAD_COOKIE = "part-$INVESTIGATION_ID-lead"
        private const val DISPLAY_COOKIE = "part-$INVESTIGATION_ID-display"
        private const val DETECTIVE_COOKIE = "part-$INVESTIGATION_ID-detective"
        private val COMMAND = FinishIntroCommand(INVESTIGATION_ID, OWNER_ID)

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val id = InvestigationIdMother.random()
            return listOf(
                Scenario(InvestigationNotFound(id), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_FOUND", "Investigation not found"),
                Scenario(CaseNotOwned(CaseIdMother.random(), UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(InvestigationAlreadyCanceled(id), HttpStatus.CONFLICT, "INVESTIGATION_ALREADY_CANCELED", "Investigation is already canceled"),
                Scenario(InvestigationAlreadyFinished(id), HttpStatus.CONFLICT, "INVESTIGATION_ALREADY_FINISHED", "Investigation is already finished"),
            )
        }
    }
}
