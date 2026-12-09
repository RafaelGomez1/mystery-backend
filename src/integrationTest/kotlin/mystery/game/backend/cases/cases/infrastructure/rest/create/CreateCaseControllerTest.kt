package mystery.game.backend.cases.cases.infrastructure.rest.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.create.ChallengeDefinition
import mystery.game.backend.cases.cases.application.create.CharacterDefinition
import mystery.game.backend.cases.cases.application.create.CreateCaseCommand
import mystery.game.backend.cases.cases.application.create.CreateCaseCommandHandler
import mystery.game.backend.cases.cases.application.create.CreateCaseResult
import mystery.game.backend.cases.cases.application.create.EvidenceDefinition
import mystery.game.backend.cases.cases.application.create.HintDefinition
import mystery.game.backend.cases.cases.application.create.MessageContentDefinition
import mystery.game.backend.cases.cases.application.create.PhoneActionDefinition
import mystery.game.backend.cases.cases.application.create.PhoneEventDefinition
import mystery.game.backend.cases.cases.application.create.SenderDefinition
import mystery.game.backend.cases.cases.application.create.StageDefinition
import mystery.game.backend.cases.cases.application.create.TriggerDefinition
import mystery.game.backend.cases.cases.domain.PurchaseId
import mystery.game.backend.cases.cases.domain.exception.CaseException
import mystery.game.backend.cases.cases.domain.exception.CasePurchaseConflict
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.cases.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.cases.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.cases.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.cases.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.cases.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.cases.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchasedAt
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.cases.domain.exception.PurchaseDateInTheFuture
import mystery.game.backend.cases.cases.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.cases.cases.infrastructure.rest.CaseExceptionHandler
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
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
import java.util.UUID
import kotlin.test.assertEquals

@WebFluxTest(controllers = [CreateCaseController::class])
@Import(CaseExceptionHandler::class)
class CreateCaseControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: CreateCaseCommandHandler

    @Test
    fun `a new case is answered with 201 and its id`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(CreateCaseResult.Created(CaseId.from(CASE_UUID)))

            post(REQUEST)
                .expectStatus().isCreated
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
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
            Mockito.`when`(handler.handle(withoutWalkthrough)).thenReturn(CreateCaseResult.Created(CaseId.from(CASE_UUID)))

            post(REQUEST.replace(""", "walkthrough": "The clock stopped at nine"""", ""))
                .expectStatus().isCreated
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `an already created case is answered with 200 and the same body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(CreateCaseResult.AlreadyCreated(CaseId.from(CASE_UUID)))

            post(REQUEST)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `a case failure is answered by the case handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(scenario.exception)

            post(REQUEST)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every CaseException subclass has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(CaseException::class.sealedSubclasses.toSet(), covered)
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

    @Test
    fun `creating needs no token and the owner is the one named in the body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(CreateCaseResult.Created(CaseId.from(CASE_UUID)))

            client.post().uri(PATH).contentType(MediaType.APPLICATION_JSON).bodyValue(REQUEST).exchange()
                .expectStatus().isCreated
                .expectBody().json("""{"id": "$CASE_ID"}""", JsonCompareMode.STRICT)
        }

    private fun post(body: String) =
        client.post().uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(body)
            .exchange()

    data class Scenario(
        val exception: CaseException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val PATH = "/v1/api/cases"
        private const val CASE_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private val CASE_UUID = UUID.fromString(CASE_ID)
        private const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val PURCHASE_ID = "0b7d5e0e-1c1a-4a53-8f55-7b0b6a4f2c11"
        private const val EVIDENCE_1 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"
        private const val EVIDENCE_2 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e02"
        private const val REFERENCE = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"

        private val REQUEST =
            """
            {
              "ownerId": "$USER_ID",
              "purchaseId": "$PURCHASE_ID",
              "caseReference": "$REFERENCE",
              "purchasedAt": "2026-03-01T09:00:00Z",
              "title": "The Manor",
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
            CreateCaseCommand(
                ownerId = USER_ID,
                purchaseId = PURCHASE_ID,
                caseReference = REFERENCE,
                purchasedAt = java.time.OffsetDateTime.parse("2026-03-01T09:00:00Z").toString(),
                title = "The Manor",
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
                """{"purchaseId": """,
                "{}",
                REQUEST.replace("\"ownerId\": \"$USER_ID\",", ""),
                REQUEST.replace("\"purchaseId\": \"$PURCHASE_ID\",", ""),
                REQUEST.replace("\"title\": \"The Manor\",", ""),
                REQUEST.replace("\"purchasedAt\": \"2026-03-01T09:00:00Z\"", "\"purchasedAt\": \"yesterday\""),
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
        fun scenarios(): List<Scenario> {
            val purchase = PurchaseId.createOrElse(PURCHASE_ID) { error("test") }
            val stage = StageIdMother.of("s1")
            val number = StageNumberMother.of(1)
            val hint = HintIdMother.named("h1")
            val character = CharacterIdMother.of("c1")
            val event = PhoneEventIdMother.of("e1")
            val evidence = EvidenceIdMother.of(EVIDENCE_1)
            val unprocessable = HttpStatus.UNPROCESSABLE_CONTENT
            return listOf(
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(InvalidCaseId("x"), HttpStatus.BAD_REQUEST, "INVALID_CASE_ID", "Invalid case id"),
                Scenario(CaseNotFound(CaseIdMother.of("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(
                    DocumentTargetNotFound(CaseIdMother.of("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"), "character"),
                    HttpStatus.NOT_FOUND,
                    "DOCUMENT_TARGET_NOT_FOUND",
                    "Document target not found",
                ),
                Scenario(InvalidPurchaseId("x"), HttpStatus.BAD_REQUEST, "INVALID_PURCHASE_ID", "Invalid purchase id"),
                Scenario(InvalidCaseReference("x"), HttpStatus.BAD_REQUEST, "INVALID_CASE_REFERENCE", "Invalid case reference"),
                Scenario(InvalidPurchasedAt("x"), HttpStatus.BAD_REQUEST, "INVALID_PURCHASED_AT", "Invalid purchase date"),
                Scenario(InvalidCaseContent("title"), HttpStatus.BAD_REQUEST, "INVALID_CASE_CONTENT", "Invalid case content"),
                Scenario(
                    InvalidCaseContent("stages[0].evidences[0].name"),
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CASE_CONTENT",
                    "Invalid case content",
                ),
                Scenario(
                    CasePurchaseConflict(purchase),
                    HttpStatus.CONFLICT,
                    "CASE_PURCHASE_CONFLICT",
                    "Purchase already belongs to another user",
                ),
                Scenario(
                    PurchaseDateInTheFuture(purchase),
                    unprocessable,
                    "PURCHASE_DATE_IN_THE_FUTURE",
                    "Purchase date is in the future",
                ),
                Scenario(CaseWithoutStages(), unprocessable, "CASE_WITHOUT_STAGES", "A case needs at least one stage"),
                Scenario(CaseWithoutCharacters(), unprocessable, "CASE_WITHOUT_CHARACTERS", "A case needs at least one character"),
                Scenario(
                    CaseWithoutCulpritSelection(),
                    unprocessable,
                    "CASE_WITHOUT_CULPRIT_SELECTION",
                    "The last stage must be the culprit selection",
                ),
                Scenario(DuplicateStageId(stage), unprocessable, "DUPLICATE_STAGE_ID", "Duplicate stage id"),
                Scenario(DuplicateStageNumber(number), unprocessable, "DUPLICATE_STAGE_NUMBER", "Duplicate stage number"),
                Scenario(
                    StageNumbersNotConsecutive(),
                    unprocessable,
                    "STAGE_NUMBERS_NOT_CONSECUTIVE",
                    "Stage numbers must start at 1 and be consecutive",
                ),
                Scenario(DuplicateCharacterId(character), unprocessable, "DUPLICATE_CHARACTER_ID", "Duplicate character id"),
                Scenario(DuplicateHintId(stage, hint), unprocessable, "DUPLICATE_HINT_ID", "Duplicate hint id"),
                Scenario(
                    DuplicateHintNumber(stage, HintNumberMother.of(1)),
                    unprocessable,
                    "DUPLICATE_HINT_NUMBER",
                    "Duplicate hint number",
                ),
                Scenario(
                    HintNumbersNotConsecutive(stage),
                    unprocessable,
                    "HINT_NUMBERS_NOT_CONSECUTIVE",
                    "Hint numbers must start at 1 and be consecutive",
                ),
                Scenario(DuplicateEvidenceId(evidence, stage), unprocessable, "DUPLICATE_EVIDENCE_ID", "Duplicate evidence id"),
                Scenario(DuplicatePhoneEventId(event), unprocessable, "DUPLICATE_PHONE_EVENT_ID", "Duplicate phone event id"),
                Scenario(
                    CulpritSelectionNotOnLastStage(stage),
                    unprocessable,
                    "CULPRIT_SELECTION_NOT_ON_LAST_STAGE",
                    "Culprit selection is only allowed on the last stage",
                ),
                Scenario(
                    CulpritNotACharacter(character),
                    unprocessable,
                    "CULPRIT_NOT_A_CHARACTER",
                    "The culprit is not a character of the case",
                ),
                Scenario(
                    PhoneEventReferencesUnknownStage(event, stage),
                    unprocessable,
                    "PHONE_EVENT_REFERENCES_UNKNOWN_STAGE",
                    "A phone event references an unknown stage",
                ),
                Scenario(
                    PhoneEventReferencesUnknownHint(event, stage, hint),
                    unprocessable,
                    "PHONE_EVENT_REFERENCES_UNKNOWN_HINT",
                    "A phone event references an unknown hint",
                ),
                Scenario(
                    PhoneEventReferencesUnknownCharacter(event, character),
                    unprocessable,
                    "PHONE_EVENT_REFERENCES_UNKNOWN_CHARACTER",
                    "A phone event references an unknown character",
                ),
            )
        }
    }
}
