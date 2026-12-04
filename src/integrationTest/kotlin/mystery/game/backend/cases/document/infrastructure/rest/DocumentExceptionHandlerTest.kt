package mystery.game.backend.cases.document.infrastructure.rest

import mystery.game.backend.cases.document.domain.exception.DocumentException
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.infrastructure.contract.DocumentErrorCode
import mystery.game.backend.shared.clock.Clock
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.time.OffsetDateTime
import kotlin.test.assertEquals

class DocumentExceptionHandlerTest {
    private val now = OffsetDateTime.parse("2026-11-29T10:00:00Z")
    private val handler =
        DocumentExceptionHandler(
            object : Clock {
                override fun now(): OffsetDateTime = now
            },
        )

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every document failure is mapped to its status, code and stable message`(scenario: DocumentErrorScenario) {
        val response = handler.handle(scenario.exception)

        assertEquals(scenario.status, response.statusCode)
        val body = checkNotNull(response.body)
        assertEquals(now, body.timestamp)
        assertEquals(DocumentErrorCode.valueOf(scenario.code), body.code)
        assertEquals(scenario.error, body.error)
    }

    @Test
    fun `the client message never carries the technical detail`() {
        val body = checkNotNull(handler.handle(InvalidDocumentKind("secret-detail")).body)

        assertEquals("Invalid document kind", body.error)
    }

    @Test
    fun `every DocumentException subclass is covered by a scenario`() {
        assertEquals(DocumentException::class.sealedSubclasses.toSet(), scenarios().map { it.exception::class }.toSet())
    }

    @Test
    fun `every document error code is produced by a scenario`() {
        assertEquals(DocumentErrorCode.entries.map { it.name }.toSet(), scenarios().map { it.code }.toSet())
    }

    companion object {
        @JvmStatic
        fun scenarios(): List<DocumentErrorScenario> = DocumentErrorScenarios.all()
    }
}
