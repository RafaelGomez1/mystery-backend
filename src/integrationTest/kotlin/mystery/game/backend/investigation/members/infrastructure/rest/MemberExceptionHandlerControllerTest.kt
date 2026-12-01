package mystery.game.backend.investigation.members.infrastructure.rest

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommand
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.investigation.members.domain.exception.DetectiveNameGenerationExhausted
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.investigation.members.domain.exception.MemberException
import mystery.game.backend.investigation.members.domain.exception.MemberNotFound
import mystery.game.backend.investigation.members.infrastructure.rest.remove.RemoveMemberController
import mystery.game.backend.investigation.members.mother.MemberIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import kotlin.test.assertEquals

@WebFluxTest(controllers = [RemoveMemberController::class])
@Import(MemberExceptionHandler::class)
class MemberExceptionHandlerControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RemoveMemberCommandHandler

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every member failure is answered by the member handler, not the global one`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            client.delete().uri(PATH).exchange()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(
                    """{"timestamp": "$NOW_JSON", "code": "${scenario.code}", "error": "${scenario.error}"}""",
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `every MemberException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(MemberException::class.sealedSubclasses.toSet(), covered)
    }

    data class Scenario(
        val exception: MemberException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/members/$MEMBER_ID"
        private val COMMAND = RemoveMemberCommand(INVESTIGATION_ID, MEMBER_ID)

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidMemberId("x"), HttpStatus.BAD_REQUEST, "INVALID_MEMBER_ID", "Invalid member id"),
                Scenario(InvestigationNotJoinable("invite code"), HttpStatus.NOT_FOUND, "INVESTIGATION_NOT_JOINABLE", "Investigation cannot be joined"),
                Scenario(
                    MemberNotFound(InvestigationIdMother.random(), MemberIdMother.random()),
                    HttpStatus.NOT_FOUND,
                    "MEMBER_NOT_FOUND",
                    "Member not found",
                ),
                Scenario(
                    DetectiveNameGenerationExhausted(5),
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "DETECTIVE_NAME_GENERATION_EXHAUSTED",
                    "Could not generate a detective name, retry later",
                ),
            )
    }
}
