package mystery.game.backend.investigation.phone.infrastructure.rest

import mystery.game.backend.infrastructure.contract.PhoneErrorCode
import mystery.game.backend.investigation.phone.domain.exception.CaseNotFound
import mystery.game.backend.investigation.phone.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.InvalidUserId
import mystery.game.backend.investigation.phone.domain.exception.PhoneException
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import java.time.OffsetDateTime
import kotlin.test.assertEquals

class PhoneExceptionHandlerTest {
    private val now = OffsetDateTime.parse("2026-11-29T10:00:00Z")
    private val handler = PhoneExceptionHandler(
        object : Clock {
            override fun now(): OffsetDateTime = now
        },
    )

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every phone failure is mapped to its status, code and stable message`(scenario: Scenario) {
        val response = handler.handle(scenario.exception)

        assertEquals(scenario.status, response.statusCode)
        assertEquals(MediaType.APPLICATION_JSON, response.headers.contentType)
        val body = checkNotNull(response.body)
        assertEquals(now, body.timestamp)
        assertEquals(scenario.code, body.code)
        assertEquals(scenario.error, body.error)
    }

    @Test
    fun `the client message never carries the technical detail`() {
        val body = checkNotNull(handler.handle(InvalidInvestigationId("secret-detail")).body)

        assertEquals("Invalid investigation id", body.error)
    }

    @Test
    fun `every PhoneException subclass is covered by a scenario`() {
        assertEquals(PhoneException::class.sealedSubclasses.toSet(), scenarios().map { it.exception::class }.toSet())
    }

    data class Scenario(
        val exception: PhoneException,
        val status: HttpStatus,
        val code: PhoneErrorCode,
        val error: String,
    )

    companion object {
        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id"),
                Scenario(PhoneNotFound(InvestigationIdMother.random()), HttpStatus.NOT_FOUND, PhoneErrorCode.PHONE_NOT_FOUND, "Phone not found"),
                Scenario(InvalidPhoneEntryNumber(-1), HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_PHONE_ENTRY_NUMBER, "Invalid phone entry number"),
                Scenario(InvalidPageSize(0), HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_PAGE_SIZE, "Invalid page size"),
                Scenario(InvalidCaseId("x"), HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_CASE_ID, "Invalid case id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, PhoneErrorCode.INVALID_USER_ID, "Invalid user id"),
                Scenario(CaseNotFound(CaseIdMother.random()), HttpStatus.NOT_FOUND, PhoneErrorCode.CASE_NOT_FOUND, "Case not found"),
            )
    }
}
