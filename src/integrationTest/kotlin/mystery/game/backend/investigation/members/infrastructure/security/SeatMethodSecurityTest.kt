package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommandHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.investigation.infrastructure.rest.finishintro.FinishIntroController
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import kotlin.test.assertEquals

@WebFluxTest(controllers = [FinishIntroController::class])
@Import(MembersSecurityConfiguration::class, InvestigationExceptionHandler::class)
class SeatMethodSecurityTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var authenticateHandler: AuthenticateMemberQueryHandler

    @MockitoBean
    private lateinit var finishIntroHandler: FinishIntroCommandHandler

    @Test
    fun `a post that is not a listed seat route still needs the bearer token even with a seat cookie`() {
        listOf(
            "/v1/api/investigations/$INVESTIGATION_ID/stages/stage-1/unlock",
            "/v1/api/investigations/$INVESTIGATION_ID/abandon",
            "/v1/api/investigations/$INVESTIGATION_ID/intro",
            "/v1/api/investigations/$INVESTIGATION_ID/intro/finish/extra",
            "/v1/api/investigations/$INVESTIGATION_ID/phone",
        ).forEach { path ->
            client.post().uri("$path?seat=lead").cookie("part-$INVESTIGATION_ID-lead", TOKEN).exchange()
                .expectStatus().isUnauthorized
                .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)
        }

        Mockito.verifyNoInteractions(authenticateHandler, finishIntroHandler)
    }

    @Test
    fun `the seat cookie does not open the intro finish route with another method`() {
        listOf(HttpMethod.GET, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE).forEach { method ->
            client.method(method).uri("/v1/api/investigations/$INVESTIGATION_ID/intro/finish?seat=lead")
                .cookie("part-$INVESTIGATION_ID-lead", TOKEN)
                .exchange()
                .expectStatus().isUnauthorized
        }

        Mockito.verifyNoInteractions(authenticateHandler, finishIntroHandler)
    }

    @Test
    fun `every seat route is a get, apart from the intro finish which is the only post`() {
        val others = SEAT_ROUTES.filter { it.method != HttpMethod.GET }

        assertEquals(listOf("/v1/api/investigations/{investigationId}/intro/finish" to HttpMethod.POST), others.map { it.pattern to it.method })
    }

    companion object {
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val TOKEN = "seat-token-value"
        private const val UNAUTHORIZED_JSON = """{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}"""
    }
}
