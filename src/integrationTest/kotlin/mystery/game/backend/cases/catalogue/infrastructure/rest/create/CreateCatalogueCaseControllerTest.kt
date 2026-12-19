package mystery.game.backend.cases.catalogue.infrastructure.rest.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.application.create.ChallengeDefinition
import mystery.game.backend.cases.catalogue.application.create.CharacterDefinition
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommand
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseResult
import mystery.game.backend.cases.catalogue.application.create.EvidenceDefinition
import mystery.game.backend.cases.catalogue.application.create.HintDefinition
import mystery.game.backend.cases.catalogue.application.create.MessageContentDefinition
import mystery.game.backend.cases.catalogue.application.create.PhoneActionDefinition
import mystery.game.backend.cases.catalogue.application.create.PhoneEventDefinition
import mystery.game.backend.cases.catalogue.application.create.IntroDefinition
import mystery.game.backend.cases.catalogue.application.create.PlayersDefinition
import mystery.game.backend.cases.catalogue.application.create.PriceDefinition
import mystery.game.backend.cases.catalogue.application.create.SenderDefinition
import mystery.game.backend.cases.catalogue.application.create.StageDefinition
import mystery.game.backend.cases.catalogue.application.create.TriggerDefinition
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenario
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseErrorScenarios
import mystery.game.backend.cases.catalogue.infrastructure.rest.CatalogueCaseExceptionHandler
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseException
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import kotlin.test.assertEquals

@WebFluxTest(controllers = [CreateCatalogueCaseController::class])
@Import(CatalogueCaseExceptionHandler::class)
class CreateCatalogueCaseControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: CreateCatalogueCaseCommandHandler

    @Test
    fun `a new catalogue case is answered with 201, its id and its generated reference`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(RESULT)

            post(REQUEST)
                .expectStatus().isCreated
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json("""{"id": "$CATALOGUE_CASE_ID", "caseReference": "$REFERENCE"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a question stage without a walkthrough reaches the handler with none`() =
        runTest {
            val withoutWalkthrough =
                COMMAND.copy(
                    stages =
                        COMMAND.stages.mapIndexed { index, stage ->
                            if (index == 0) stage.copy(challenge = ChallengeDefinition.Question("Who?", "Nobody", null)) else stage
                        },
                )
            Mockito.`when`(handler.handle(withoutWalkthrough)).thenReturn(RESULT)

            post(REQUEST.replace(""", "walkthrough": "The clock stopped at nine"""", ""))
                .expectStatus().isCreated
                .expectBody().json("""{"id": "$CATALOGUE_CASE_ID", "caseReference": "$REFERENCE"}""", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a catalogue case failure is answered by the catalogue case handler`(scenario: CatalogueCaseErrorScenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post(REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every CatalogueCaseException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(CatalogueCaseException::class.sealedSubclasses.toSet(), covered)
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    fun `an invalid body is answered with 400 INVALID_REQUEST and never reaches the handler`(body: String) {
        post(body)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a body that is not json is answered with 415 INVALID_REQUEST`() {
        client.mutateWith(adminTokenWithScopes(SCOPE)).post().uri(PATH)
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

    @Test
    fun `creating without a token is answered with 401 and the handler is not called`() {
        client.post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `creating with an admin token the decoder does not accept is answered with 401 and the handler is not called`() {
        client.mutateWith(bearer(adminTokenDecoder.unacceptedToken(adminClientId))).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `creating with an admin token without the scope is answered with 403 and the handler is not called`() {
        client.mutateWith(adminTokenWithScopes()).post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `creating with a user token is answered with 403 even with the scope and the handler is not called`() {
        client.mutateWith(jwtWithScopes(USER_ID, SCOPE)).post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
            .expectStatus().isForbidden
            .expectHeader().contentType(MediaType.APPLICATION_JSON)
            .expectBody().json("""{"timestamp": "$NOW_JSON", "code": "FORBIDDEN", "error": "Forbidden"}""", JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun post(body: String): WebTestClient.ResponseSpec =
        client.mutateWith(adminTokenWithScopes(SCOPE)).post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    companion object {
        private const val PATH = "/v1/api/catalogue/cases"
        private const val SCOPE = "catalogue:create"
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val CATALOGUE_CASE_ID = "5a0e8c34-91b7-4d62-a3f8-6c2d7b1e9f40"
        private const val REFERENCE = "K7M2Q9XA"
        private const val EVIDENCE_1 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"
        private const val EVIDENCE_2 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e02"
        private val RESULT = CreateCatalogueCaseResult(CatalogueCaseIdMother.of(CATALOGUE_CASE_ID), CaseReferenceMother.of(REFERENCE))

        private val REQUEST =
            """
            {
              "title": "The Manor",
              "price": {"amountMinor": 1999, "currency": "EUR"},
              "genre": "MURDER",
              "difficulty": "MEDIUM",
              "players": {"min": 2, "max": 5},
              "durationMinutes": 90,
              "synopsis": "A body in the library",
              "intro": {"id": "intro", "title": "Opening scene"},
              "stages": [
                {
                  "id": "s1", "number": 1, "title": "Stage s1",
                  "challenge": {"type": "question", "text": "Who?", "solution": "Nobody", "walkthrough": "The clock stopped at nine"},
                  "hints": [
                    {"id": "${HintIdMother.raw("h1")}", "text": "Look closer", "number": 1},
                    {"id": "${HintIdMother.raw("h2")}", "text": "Look again", "number": 2}
                  ],
                  "evidences": [{"id": "$EVIDENCE_1", "name": "Torn letter"}, {"id": "$EVIDENCE_2", "name": "Muddy boots"}]
                },
                {
                  "id": "s2", "number": 2, "title": "Stage s2",
                  "challenge": {"type": "culpritSelection", "culprit": "c1", "walkthrough": "It was Ada"},
                  "hints": []
                }
              ],
              "characters": [
                {"id": "c1", "name": "Ada"},
                {"id": "c2", "name": "Bob"}
              ],
              "phoneEvents": [
                {
                  "id": "e1", "trigger": {"type": "stageUnlocked", "stage": "s1"}, "delaySeconds": 5,
                  "action": {"type": "message", "sender": {"type": "known", "character": "c2"}, "content": {"type": "text", "text": "Hi"}}
                },
                {
                  "id": "e2", "trigger": {"type": "hintRevealed", "stage": "s1", "hint": "${HintIdMother.raw("h1")}"}, "delaySeconds": 0,
                  "action": {"type": "message", "sender": {"type": "unknown", "label": "Unknown number"}, "content": {"type": "image", "key": "images/a.png"}}
                },
                {
                  "id": "e3", "trigger": {"type": "solutionRevealed", "stage": "s1"}, "delaySeconds": 30,
                  "action": {"type": "call", "caller": {"type": "known", "character": "c1"}, "recording": "calls/x.mp3"}
                },
                {
                  "id": "e4", "trigger": {"type": "stageUnlocked", "stage": "s2"}, "delaySeconds": 0,
                  "action": {"type": "message", "sender": {"type": "known", "character": "c1"}, "content": {"type": "voiceNote", "key": "voice/v.mp3"}}
                }
              ]
            }
            """.trimIndent()

        private val COMMAND =
            CreateCatalogueCaseCommand(
                title = "The Manor",
                price = PriceDefinition(1999, "EUR"),
                genre = "MURDER",
                difficulty = "MEDIUM",
                players = PlayersDefinition(2, 5),
                durationMinutes = 90,
                synopsis = "A body in the library",
                intro = IntroDefinition("intro", "Opening scene"),
                stages =
                    listOf(
                        StageDefinition(
                            "s1",
                            1,
                            "Stage s1",
                            ChallengeDefinition.Question("Who?", "Nobody", "The clock stopped at nine"),
                            listOf(
                                HintDefinition(HintIdMother.raw("h1"), 1, "Look closer"),
                                HintDefinition(HintIdMother.raw("h2"), 2, "Look again"),
                            ),
                            listOf(EvidenceDefinition(EVIDENCE_1, "Torn letter"), EvidenceDefinition(EVIDENCE_2, "Muddy boots")),
                        ),
                        StageDefinition(
                            "s2",
                            2,
                            "Stage s2",
                            ChallengeDefinition.CulpritSelection("c1", "It was Ada"),
                            emptyList(),
                            emptyList(),
                        ),
                    ),
                characters =
                    listOf(
                        CharacterDefinition("c1", "Ada"),
                        CharacterDefinition("c2", "Bob"),
                    ),
                phoneEvents =
                    listOf(
                        PhoneEventDefinition(
                            "e1",
                            TriggerDefinition.StageUnlocked("s1"),
                            5,
                            PhoneActionDefinition.Message(SenderDefinition.Known("c2"), MessageContentDefinition.Text("Hi")),
                        ),
                        PhoneEventDefinition(
                            "e2",
                            TriggerDefinition.HintRevealed("s1", HintIdMother.raw("h1")),
                            0,
                            PhoneActionDefinition.Message(
                                SenderDefinition.Unknown("Unknown number"),
                                MessageContentDefinition.Image("images/a.png"),
                            ),
                        ),
                        PhoneEventDefinition(
                            "e3",
                            TriggerDefinition.SolutionRevealed("s1"),
                            30,
                            PhoneActionDefinition.Call(SenderDefinition.Known("c1"), "calls/x.mp3"),
                        ),
                        PhoneEventDefinition(
                            "e4",
                            TriggerDefinition.StageUnlocked("s2"),
                            0,
                            PhoneActionDefinition.Message(SenderDefinition.Known("c1"), MessageContentDefinition.VoiceNote("voice/v.mp3")),
                        ),
                    ),
            )

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun invalidBodies(): List<String> =
            listOf(
                """{"title": """,
                "{}",
                REQUEST.replace("\"title\": \"The Manor\",", ""),
                REQUEST.replace("\"price\": {\"amountMinor\": 1999, \"currency\": \"EUR\"},", ""),
                REQUEST.replace("\"genre\": \"MURDER\",", ""),
                REQUEST.replace("\"difficulty\": \"MEDIUM\",", ""),
                REQUEST.replace("\"players\": {\"min\": 2, \"max\": 5},", ""),
                REQUEST.replace("\"min\": 2, ", ""),
                REQUEST.replace("\"max\": 5", "\"max\": \"many\""),
                REQUEST.replace("\"durationMinutes\": 90,", ""),
                REQUEST.replace("\"durationMinutes\": 90", "\"durationMinutes\": \"long\""),
                REQUEST.replace("\"synopsis\": \"A body in the library\",", ""),
                REQUEST.replace("\"intro\": {\"id\": \"intro\", \"title\": \"Opening scene\"},", ""),
                REQUEST.replace("\"id\": \"intro\", ", ""),
                REQUEST.replace(", \"title\": \"Opening scene\"", ""),
                REQUEST.replace("\"amountMinor\": 1999, ", ""),
                REQUEST.replace("\"amountMinor\": 1999", "\"amountMinor\": \"cheap\""),
                REQUEST.replace(", \"currency\": \"EUR\"", ""),
                REQUEST.replace("\"currency\": \"EUR\"", "\"currency\": [\"EUR\"]"),
                REQUEST.replace("\"title\": \"Stage s1\",", ""),
                REQUEST.replace("\"number\": 1, ", ""),
                REQUEST.replace("\"number\": 1,", "\"number\": 0,"),
                REQUEST.replace("\"number\": 1,", "\"number\": \"one\","),
                REQUEST.replace(", \"number\": 2}", "}"),
                REQUEST.replace("\"number\": 2}", "\"number\": 0}"),
                REQUEST.replace("\"number\": 2}", "\"number\": -3}"),
                REQUEST.replace("\"number\": 2}", "\"number\": \"two\"}"),
                REQUEST.replace("\"type\": \"question\"", "\"type\": \"riddle\""),
                REQUEST.replace("\"type\": \"stageUnlocked\", \"stage\": \"s1\"", "\"type\": \"stageUnlocked\""),
                REQUEST.replace("\"delaySeconds\": 5", "\"delaySeconds\": \"soon\""),
                REQUEST.replace("\"delaySeconds\": 5", "\"delaySeconds\": -1"),
                REQUEST.replace("\"culprit\": \"c1\", ", ""),
                REQUEST.replace(", \"name\": \"Torn letter\"", ""),
                REQUEST.replace("\"id\": \"$EVIDENCE_1\", ", ""),
                REQUEST.replace("\"id\": \"$EVIDENCE_1\"", "\"id\": \"not-a-uuid\""),
            )

        @JvmStatic
        fun scenarios(): List<CatalogueCaseErrorScenario> = CatalogueCaseErrorScenarios.all()
    }
}
