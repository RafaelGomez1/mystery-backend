package mystery.game.backend.investigation.events.infrastructure.rest

import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.infrastructure.rest.record.RecordInvestigationEventController
import mystery.game.backend.investigation.events.infrastructure.rest.search.SearchInvestigationEventsController
import mystery.game.backend.investigation.events.infrastructure.rest.stream.StreamInvestigationEventsController
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean

@WebFluxTest(
    controllers = [
        RecordInvestigationEventController::class,
        SearchInvestigationEventsController::class,
        StreamInvestigationEventsController::class,
    ],
)
@Import(InvestigationEventExceptionHandler::class)
@TestPropertySource(properties = ["mystery.security.open-investigation-events=false"])
class InvestigationEventsSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var recordHandler: RecordInvestigationEventsCommandHandler

    @MockitoBean
    private lateinit var searchHandler: SearchInvestigationEventsQueryHandler

    @MockitoBean
    private lateinit var latestHandler: FindLatestSequenceQueryHandler

    @Test
    fun `recording an event without a token is unauthorized when the open events property is off`() {
        client.post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"type": "stage.unlocked", "stage": "2", "progressVersion": 3}""")
            .exchange()
            .expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(recordHandler)
    }

    @Test
    fun `listing events without a token is unauthorized when the open events property is off`() {
        client.get().uri(HISTORY_PATH).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(searchHandler)
    }

    @Test
    fun `subscribing to the stream without a token is unauthorized when the open events property is off`() {
        client.get().uri("$PATH?role=DISPLAY").accept(MediaType.TEXT_EVENT_STREAM).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(searchHandler, latestHandler)
    }

    @Test
    fun `the old unversioned event paths are unauthorized without a token`() {
        client.post().uri("/api/investigations/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/events")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"type": "stage.unlocked", "stage": "2", "progressVersion": 3}""")
            .exchange()
            .expectStatus().isUnauthorized
        client.get().uri("/api/investigations/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/events?role=DISPLAY")
            .accept(MediaType.TEXT_EVENT_STREAM).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(recordHandler, searchHandler, latestHandler)
    }

    private companion object {
        const val PATH = "/v1/api/investigations/6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10/events"
        const val HISTORY_PATH = "$PATH/history"
    }
}
