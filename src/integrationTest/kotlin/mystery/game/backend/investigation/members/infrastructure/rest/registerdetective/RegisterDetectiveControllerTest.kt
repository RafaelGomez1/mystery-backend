package mystery.game.backend.investigation.members.infrastructure.rest.registerdetective

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommand
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.exception.DetectiveNameGenerationExhausted
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.investigation.members.domain.exception.MemberException
import mystery.game.backend.investigation.members.infrastructure.rest.MemberExceptionHandler
import mystery.game.backend.investigation.members.mother.DetectiveNameMother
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
import java.time.OffsetDateTime

@WebFluxTest(controllers = [RegisterDetectiveController::class])
@Import(MemberExceptionHandler::class)
class RegisterDetectiveControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterDetectiveCommandHandler

    @Test
    fun `registering a detective is answered with 201 and the whole member`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(MemberRegistration.Created(detective(), MemberTokenMother.of(TOKEN)))

            post(REQUEST)
                .expectStatus().isCreated
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "id": "$MEMBER_ID",
                      "investigationId": "$INVESTIGATION_ID",
                      "role": "DETECTIVE",
                      "name": "Bold Fox",
                      "registeredAt": "2026-11-29T09:30:00Z"
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
                .returnResult()
                .let { assertPartCookie(it.responseHeaders[HttpHeaders.SET_COOKIE], INVESTIGATION_ID, TOKEN) }
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a member failure is answered by the member handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post(REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `a malformed body is answered with 400 INVALID_REQUEST`() {
        post("""{"inviteCode": """)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a missing inviteCode is answered with 400 INVALID_REQUEST`() {
        post("{}")
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not json is answered with 415 INVALID_REQUEST`() {
        client.post().uri(PATH)
            .contentType(MediaType.TEXT_PLAIN)
            .bodyValue(REQUEST)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            post(REQUEST)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    private fun post(body: String) =
        client.post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    private fun detective() =
        MemberMother.detective(
            id = MemberIdMother.of(MEMBER_ID),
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
        private const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val TOKEN = "detective-token-value"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/members/detective"
        private const val REQUEST = """{"inviteCode": "payload.signature"}"""
        private val COMMAND = RegisterDetectiveCommand(investigationId = INVESTIGATION_ID, inviteCode = "payload.signature")

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId(INVESTIGATION_ID), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvestigationNotJoinable("invite code"), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_JOINABLE", "Investigation cannot be joined"),
                Scenario(
                    DetectiveNameGenerationExhausted(5),
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "DETECTIVE_NAME_GENERATION_EXHAUSTED",
                    "Could not generate a detective name, retry later",
                ),
            )
    }
}
