package mystery.game.backend.investigation.board.infrastructure.rest

import mystery.game.backend.investigation.board.domain.exception.BoardException
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.infrastructure.contract.BoardErrorCode
import mystery.game.backend.shared.clock.Clock
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.http.MediaType
import java.time.OffsetDateTime
import kotlin.test.assertEquals

class BoardExceptionHandlerTest {
    private val now = OffsetDateTime.parse("2026-11-29T10:00:00Z")
    private val handler =
        BoardExceptionHandler(
            object : Clock {
                override fun now(): OffsetDateTime = now
            },
        )

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every board failure is mapped to its status, code and stable message`(scenario: BoardErrorScenario) {
        val response = handler.handle(scenario.exception)

        assertEquals(scenario.status, response.statusCode)
        assertEquals(MediaType.APPLICATION_JSON, response.headers.contentType)
        val body = checkNotNull(response.body)
        assertEquals(now, body.timestamp)
        assertEquals(BoardErrorCode.valueOf(scenario.code), body.code)
        assertEquals(scenario.error, body.error)
    }

    @Test
    fun `the client message never carries the technical detail`() {
        val body = checkNotNull(handler.handle(InvalidInvestigationId("secret-detail")).body)

        assertEquals("Invalid investigation id", body.error)
    }

    @Test
    fun `every BoardException subclass is covered by a scenario`() {
        assertEquals(BoardException::class.sealedSubclasses.toSet(), scenarios().map { it.exception::class }.toSet())
    }

    @Test
    fun `every board error code is produced by a scenario`() {
        assertEquals(BoardErrorCode.entries.map { it.name }.toSet(), scenarios().map { it.code }.toSet())
    }

    companion object {
        @JvmStatic
        fun scenarios(): List<BoardErrorScenario> = BoardErrorScenarios.all()
    }
}
