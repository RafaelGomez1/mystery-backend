package mystery.game.backend.shared.rest

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.security.SecurityConfiguration
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime

@Import(SecurityConfiguration::class, GlobalExceptionHandler::class)
abstract class AbstractControllerTest {
    @Autowired
    protected lateinit var client: WebTestClient

    @MockitoBean
    protected lateinit var clock: Clock

    @BeforeEach
    fun stubClock() {
        Mockito.`when`(clock.now()).thenReturn(NOW)
    }

    companion object {
        val NOW: OffsetDateTime = OffsetDateTime.parse("2026-11-29T10:00:00Z")
        const val NOW_JSON = "2026-11-29T10:00:00Z"
    }
}
