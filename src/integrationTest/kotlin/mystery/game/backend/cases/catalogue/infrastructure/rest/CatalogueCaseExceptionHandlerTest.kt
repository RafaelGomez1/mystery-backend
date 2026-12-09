package mystery.game.backend.cases.catalogue.infrastructure.rest

import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseException
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.infrastructure.contract.CatalogueCaseErrorCode
import mystery.game.backend.shared.clock.Clock
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.time.OffsetDateTime
import kotlin.test.assertEquals

class CatalogueCaseExceptionHandlerTest {
    private val now = OffsetDateTime.parse("2026-11-29T10:00:00Z")
    private val handler =
        CatalogueCaseExceptionHandler(
            object : Clock {
                override fun now(): OffsetDateTime = now
            },
        )

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `every catalogue case failure is mapped to its status, code and stable message`(scenario: CatalogueCaseErrorScenario) {
        val response = handler.handle(scenario.exception)

        assertEquals(scenario.status, response.statusCode)
        val body = checkNotNull(response.body)
        assertEquals(now, body.timestamp)
        assertEquals(CatalogueCaseErrorCode.valueOf(scenario.code), body.code)
        assertEquals(scenario.error, body.error)
    }

    @Test
    fun `the client message never carries the technical detail`() {
        val body = checkNotNull(handler.handle(InvalidCatalogueCaseId("secret-detail")).body)

        assertEquals("Invalid catalogue case id", body.error)
    }

    @Test
    fun `every CatalogueCaseException subclass is covered by a scenario`() {
        assertEquals(CatalogueCaseException::class.sealedSubclasses.toSet(), scenarios().map { it.exception::class }.toSet())
    }

    @Test
    fun `every catalogue case error code is produced by a scenario`() {
        assertEquals(CatalogueCaseErrorCode.entries.map { it.name }.toSet(), scenarios().map { it.code }.toSet())
    }

    companion object {
        @JvmStatic
        fun scenarios(): List<CatalogueCaseErrorScenario> = CatalogueCaseErrorScenarios.all()
    }
}
