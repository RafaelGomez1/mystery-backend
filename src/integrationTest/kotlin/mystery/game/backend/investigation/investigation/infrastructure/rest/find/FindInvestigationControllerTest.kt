package mystery.game.backend.investigation.investigation.infrastructure.rest.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQuery
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQueryHandler
import mystery.game.backend.investigation.investigation.application.find.InvestigationState
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidDisplayCode
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationException
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.infrastructure.rest.InvestigationExceptionHandler
import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.mother.AccusationPhaseMother
import mystery.game.backend.investigation.investigation.mother.AttemptsLeftMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.DisclosedChallengeMother
import mystery.game.backend.investigation.investigation.mother.DisclosedStageMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother
import mystery.game.backend.investigation.investigation.domain.DisclosedHint
import mystery.game.backend.investigation.investigation.mother.DisclosedHintMother
import mystery.game.backend.investigation.investigation.mother.HintTextMother
import mystery.game.backend.investigation.investigation.mother.InvestigationStateMother
import mystery.game.backend.investigation.investigation.mother.InvestigationStatusMother
import mystery.game.backend.investigation.investigation.mother.QuestionTextMother
import mystery.game.backend.investigation.investigation.mother.SolutionTextMother
import mystery.game.backend.investigation.investigation.mother.StageTitleMother
import mystery.game.backend.investigation.investigation.mother.WalkthroughTextMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import kotlin.reflect.KClass
import kotlin.test.assertEquals

@WebFluxTest(controllers = [FindInvestigationController::class])
@Import(InvestigationExceptionHandler::class)
class FindInvestigationControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: FindInvestigationQueryHandler

    @Test
    fun `the lead and the display get every hint with its revealed flag and the solution of a question stage`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = "The butler had the key", walkthrough = "The spare key was copied last winter"))

            listOf(ParticipantRole.LEAD, ParticipantRole.DISPLAY).forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody().json(
                        """
                        {
                          "id": "$INVESTIGATION_ID",
                          "caseId": "$CASE_ID",
                          "status": "ONGOING",
                          "startedAt": "2026-11-28T09:00:00Z",
                          "hintsUsed": 2,
                          "accusationAttemptsLeft": 1,
                          "accusedCharacters": [],
                          "currentStage": {
                            "kind": "CHALLENGE",
                            "id": "arrival",
                            "number": 2,
                            "title": "The arrival",
                            "totalStages": 4,
                            "isLastStage": false,
                            "challenge": {"type": "question", "text": "Who opened the door?"},
                            "hints": [
                              {"id": "$HINT_1", "number": 1, "text": "Look at the lock", "revealed": true},
                              {"id": "$HINT_2", "number": 2, "text": "Check the guest list", "revealed": true},
                              {"id": "$HINT_3", "number": 3, "text": "Ask the cook", "revealed": false}
                            ],
                            "solution": "The butler had the key",
                            "walkthrough": "The spare key was copied last winter",
                            "solutionRevealed": true
                          }
                        }
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `an intro that is not started is returned as the INTRO stage to every role without challenge, hints or totals`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(introState(IntroPhaseMother.notStarted()))

            ParticipantRole.entries.forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectBody().json(introJson(role, "NOT_STARTED"), JsonCompareMode.STRICT)
            }
        }

    @Test
    fun `a started intro is returned as the INTRO stage in the STARTED phase`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(introState(IntroPhaseMother.started(STARTED_AT.plusMinutes(1))))

            ParticipantRole.entries.forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectBody().json(introJson(role, "STARTED"), JsonCompareMode.STRICT)
            }
        }

    @Test
    fun `a revealed question stage without a walkthrough has no walkthrough key`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = "The butler had the key", hints = emptyList(), hintsUsed = 0))

            get(ParticipantRole.LEAD)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "hintsUsed": 0,
                      "accusationAttemptsLeft": 1,
                      "accusedCharacters": [],
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "arrival",
                        "number": 2,
                        "title": "The arrival",
                        "totalStages": 4,
                        "isLastStage": false,
                        "challenge": {"type": "question", "text": "Who opened the door?"},
                        "hints": [],
                        "solution": "The butler had the key",
                        "solutionRevealed": true
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a detective gets only the revealed hints without the revealed flag, the revealed solution, and no hintsUsed or accusationAttemptsLeft`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = "The butler had the key", walkthrough = "The spare key was copied last winter"))

            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "arrival",
                        "number": 2,
                        "title": "The arrival",
                        "totalStages": 4,
                        "isLastStage": false,
                        "challenge": {"type": "question", "text": "Who opened the door?"},
                        "hints": [
                          {"id": "$HINT_1", "number": 1, "text": "Look at the lock"},
                          {"id": "$HINT_2", "number": 2, "text": "Check the guest list"}
                        ],
                        "solution": "The butler had the key",
                        "walkthrough": "The spare key was copied last winter",
                        "solutionRevealed": true
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a detective whose investigation has no revealed hint gets an empty hint list and no solution before it is revealed`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = null, hints = unrevealedHints(), hintsUsed = 0))

            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "arrival",
                        "number": 2,
                        "title": "The arrival",
                        "totalStages": 4,
                        "isLastStage": false,
                        "challenge": {"type": "question", "text": "Who opened the door?"},
                        "hints": [],
                        "solutionRevealed": false
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a detective gets no walkthrough key when the revealed question stage has none`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = "The butler had the key", hints = emptyList(), hintsUsed = 0))

            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "arrival",
                        "number": 2,
                        "title": "The arrival",
                        "totalStages": 4,
                        "isLastStage": false,
                        "challenge": {"type": "question", "text": "Who opened the door?"},
                        "hints": [],
                        "solution": "The butler had the key",
                        "solutionRevealed": true
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `the lead and the display get every hint as not revealed while none is revealed`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = null, hints = unrevealedHints(), hintsUsed = 0))

            listOf(ParticipantRole.LEAD, ParticipantRole.DISPLAY).forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectBody().json(
                        """
                        {
                          "id": "$INVESTIGATION_ID",
                          "caseId": "$CASE_ID",
                          "status": "ONGOING",
                          "startedAt": "2026-11-28T09:00:00Z",
                          "hintsUsed": 0,
                          "accusationAttemptsLeft": 1,
                          "accusedCharacters": [],
                          "currentStage": {
                            "kind": "CHALLENGE",
                            "id": "arrival",
                            "number": 2,
                            "title": "The arrival",
                            "totalStages": 4,
                            "isLastStage": false,
                            "challenge": {"type": "question", "text": "Who opened the door?"},
                            "hints": [
                              {"id": "$HINT_1", "number": 1, "text": "Look at the lock", "revealed": false},
                              {"id": "$HINT_2", "number": 2, "text": "Check the guest list", "revealed": false},
                              {"id": "$HINT_3", "number": 3, "text": "Ask the cook", "revealed": false}
                            ],
                            "solutionRevealed": false
                          }
                        }
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `a question stage whose solution is not revealed has no solution key, and a stage without hints has an empty hint list`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(questionState(solution = null, hints = emptyList(), hintsUsed = 0))

            get(ParticipantRole.LEAD)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "hintsUsed": 0,
                      "accusationAttemptsLeft": 1,
                      "accusedCharacters": [],
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "arrival",
                        "number": 2,
                        "title": "The arrival",
                        "totalStages": 4,
                        "isLastStage": false,
                        "challenge": {"type": "question", "text": "Who opened the door?"},
                        "hints": [],
                        "solutionRevealed": false
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a culprit selection stage has no text and shows its walkthrough to the display and the lead only`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(culpritSelectionState(walkthrough = "It was the gardener"))

            listOf(ParticipantRole.LEAD, ParticipantRole.DISPLAY).forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectBody().json(
                        """
                        {
                          "id": "$INVESTIGATION_ID",
                          "caseId": "$CASE_ID",
                          "status": "FINISHED",
                          "startedAt": "2026-11-28T09:00:00Z",
                          "hintsUsed": 1,
                          "accusationAttemptsLeft": 1,
                          "accusedCharacters": [],
                          "currentStage": {
                            "kind": "CHALLENGE",
                            "id": "accusation",
                            "number": 4,
                            "title": "The accusation",
                            "totalStages": 4,
                            "isLastStage": true,
                            "challenge": {"type": "culpritSelection"},
                            "hints": [{"id": "$HINT_1", "number": 1, "text": "Look at the lock", "revealed": true}],
                            "solution": "It was the gardener",
                            "walkthrough": "It was the gardener",
                            "solutionRevealed": true
                          }
                        }
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "FINISHED",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "accusation",
                        "number": 4,
                        "title": "The accusation",
                        "totalStages": 4,
                        "isLastStage": true,
                        "challenge": {"type": "culpritSelection"},
                        "hints": [{"id": "$HINT_1", "number": 1, "text": "Look at the lock"}]
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a detective is not told that the walkthrough of the last stage is revealed while the investigation is ongoing`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY))
                .thenReturn(culpritSelectionState(walkthrough = "It was the gardener", status = InvestigationStatusMother.ongoing(STARTED_AT)))

            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "accusation",
                        "number": 4,
                        "title": "The accusation",
                        "totalStages": 4,
                        "isLastStage": true,
                        "challenge": {"type": "culpritSelection"},
                        "hints": [{"id": "$HINT_1", "number": 1, "text": "Look at the lock"}]
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a culprit selection stage whose walkthrough is not revealed has no solution key`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(culpritSelectionState(walkthrough = null))

            get(ParticipantRole.DISPLAY)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "FINISHED",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "hintsUsed": 1,
                      "accusationAttemptsLeft": 1,
                      "accusedCharacters": [],
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "accusation",
                        "number": 4,
                        "title": "The accusation",
                        "totalStages": 4,
                        "isLastStage": true,
                        "challenge": {"type": "culpritSelection"},
                        "hints": [{"id": "$HINT_1", "number": 1, "text": "Look at the lock", "revealed": true}],
                        "solutionRevealed": false
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `the lead and the display get the start of the accusation and the accused characters in order`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(accusationStartedState())

            listOf(ParticipantRole.LEAD, ParticipantRole.DISPLAY).forEach { role ->
                get(role)
                    .expectStatus().isOk
                    .expectBody().json(
                        """
                        {
                          "id": "$INVESTIGATION_ID",
                          "caseId": "$CASE_ID",
                          "status": "ONGOING",
                          "startedAt": "2026-11-28T09:00:00Z",
                          "hintsUsed": 1,
                          "accusationAttemptsLeft": 1,
                          "accusationStartedAt": "2026-11-28T11:30:00Z",
                          "accusedCharacters": ["ada", "bob"],
                          "currentStage": {
                            "kind": "CHALLENGE",
                            "id": "accusation",
                            "number": 4,
                            "title": "The accusation",
                            "totalStages": 4,
                            "isLastStage": true,
                            "challenge": {"type": "culpritSelection"},
                            "hints": [],
                            "solutionRevealed": false
                          }
                        }
                        """.trimIndent(),
                        JsonCompareMode.STRICT,
                    )
            }
        }

    @Test
    fun `a detective gets neither the start of the accusation nor the accused characters but gets isLastStage`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenReturn(accusationStartedState())

            get(ParticipantRole.DETECTIVE)
                .expectStatus().isOk
                .expectBody().json(
                    """
                    {
                      "id": "$INVESTIGATION_ID",
                      "caseId": "$CASE_ID",
                      "status": "ONGOING",
                      "startedAt": "2026-11-28T09:00:00Z",
                      "currentStage": {
                        "kind": "CHALLENGE",
                        "id": "accusation",
                        "number": 4,
                        "title": "The accusation",
                        "totalStages": 4,
                        "isLastStage": true,
                        "challenge": {"type": "culpritSelection"},
                        "hints": []
                      }
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation failure is answered by the investigation handler`(scenario: Scenario) =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(scenario.exception)

            get(ParticipantRole.LEAD)
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `every failure this operation can raise has a controller scenario`() {
        val covered = scenarios().map { it.exception::class }.toSet()

        assertEquals(InvestigationException::class.sealedSubclasses.toSet() - NOT_RAISED, covered)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(QUERY)).thenThrow(IllegalStateException("database down"))

            get(ParticipantRole.LEAD)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `a seat of another investigation is answered with 500 without leaking its message and the handler is not called`() {
        seat(ParticipantRole.LEAD, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `reading without the seat cookie is answered with 401 and the handler is not called`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    private fun get(role: ParticipantRole) = seat(role).get().uri(PATH).exchange()

    private fun seat(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient =
        client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, CASE_ID, OWNER_ID, role)))

    private fun questionState(
        solution: String?,
        walkthrough: String? = null,
        hints: List<DisclosedHint> = threeHintsTwoRevealed(),
        hintsUsed: Int = hints.count { it.revealed },
    ): InvestigationState =
        InvestigationStateMother.random(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            startedAt = STARTED_AT,
            status = InvestigationStatusMother.ongoing(STARTED_AT),
            hintsUsed = HintCountMother.of(hintsUsed),
            accusationAttemptsLeft = AttemptsLeftMother.after(FailedAccusations.MAX_ACCUSATION_ATTEMPTS - ATTEMPTS_LEFT),
            accusation = AccusationPhaseMother.notStarted(),
            accusedCharacters = emptyList(),
            stage =
                DisclosedStageMother.question(
                    isLast = false,
                    id = StageIdMother.of("arrival"),
                    number = StageNumberMother.of(2),
                    title = StageTitleMother.of("The arrival"),
                    challenge =
                        DisclosedChallengeMother.question(
                            QuestionTextMother.of("Who opened the door?"),
                            solution?.let { SolutionTextMother.of(it) },
                            walkthrough?.let { WalkthroughTextMother.of(it) },
                        ),
                    hints = hints,
                ),
            totalStages = 4,
        )

    private fun introState(phase: IntroPhase): InvestigationState =
        InvestigationStateMother.random(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            startedAt = STARTED_AT,
            status = InvestigationStatusMother.ongoing(STARTED_AT),
            hintsUsed = HintCountMother.of(0),
            accusationAttemptsLeft = AttemptsLeftMother.after(FailedAccusations.MAX_ACCUSATION_ATTEMPTS - ATTEMPTS_LEFT),
            accusation = AccusationPhaseMother.notStarted(),
            accusedCharacters = emptyList(),
            stage = DisclosedStageMother.intro(id = StageIdMother.of("intro"), title = StageTitleMother.of("The letter"), phase = phase),
            totalStages = 4,
        )

    private fun introJson(
        role: ParticipantRole,
        phase: String,
    ): String {
        val progress =
            if (role == ParticipantRole.DETECTIVE) {
                ""
            } else {
                """
                  "hintsUsed": 0,
                  "accusationAttemptsLeft": 1,
                  "accusedCharacters": [],"""
            }
        return """
            {
              "id": "$INVESTIGATION_ID",
              "caseId": "$CASE_ID",
              "status": "ONGOING",
              "startedAt": "2026-11-28T09:00:00Z",$progress
              "currentStage": {"kind": "INTRO", "id": "intro", "title": "The letter", "phase": "$phase"}
            }
            """.trimIndent()
    }

    private fun accusationStartedState(): InvestigationState =
        InvestigationStateMother.random(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            startedAt = STARTED_AT,
            status = InvestigationStatusMother.ongoing(STARTED_AT),
            hintsUsed = HintCountMother.of(1),
            accusationAttemptsLeft = AttemptsLeftMother.after(FailedAccusations.MAX_ACCUSATION_ATTEMPTS - ATTEMPTS_LEFT),
            accusation = AccusationPhaseMother.started(ACCUSATION_STARTED_AT),
            accusedCharacters = listOf(CharacterIdMother.of("ada"), CharacterIdMother.of("bob")),
            stage =
                DisclosedStageMother.culpritSelection(
                    isLast = true,
                    id = StageIdMother.of("accusation"),
                    number = StageNumberMother.of(4),
                    title = StageTitleMother.of("The accusation"),
                    challenge = DisclosedChallengeMother.culpritSelection(null),
                    hints = emptyList(),
                ),
            totalStages = 4,
        )

    private fun culpritSelectionState(
        walkthrough: String?,
        status: InvestigationStatus = InvestigationStatusMother.finished(STARTED_AT.plusHours(1)),
    ): InvestigationState =
        InvestigationStateMother.random(
            id = InvestigationIdMother.of(INVESTIGATION_ID),
            caseId = CaseIdMother.of(CASE_ID),
            startedAt = STARTED_AT,
            status = status,
            hintsUsed = HintCountMother.of(1),
            accusationAttemptsLeft = AttemptsLeftMother.after(FailedAccusations.MAX_ACCUSATION_ATTEMPTS - ATTEMPTS_LEFT),
            accusation = AccusationPhaseMother.notStarted(),
            accusedCharacters = emptyList(),
            stage =
                DisclosedStageMother.culpritSelection(
                    isLast = true,
                    id = StageIdMother.of("accusation"),
                    number = StageNumberMother.of(4),
                    title = StageTitleMother.of("The accusation"),
                    challenge = DisclosedChallengeMother.culpritSelection(walkthrough?.let { WalkthroughTextMother.of(it) }),
                    hints = listOf(disclosedHint(1, HINT_1, "Look at the lock", revealed = true)),
                ),
            totalStages = 4,
        )

    private fun threeHintsTwoRevealed() =
        listOf(
            disclosedHint(1, HINT_1, "Look at the lock", revealed = true),
            disclosedHint(2, HINT_2, "Check the guest list", revealed = true),
            disclosedHint(3, HINT_3, "Ask the cook", revealed = false),
        )

    private fun unrevealedHints() =
        listOf(
            disclosedHint(1, HINT_1, "Look at the lock", revealed = false),
            disclosedHint(2, HINT_2, "Check the guest list", revealed = false),
            disclosedHint(3, HINT_3, "Ask the cook", revealed = false),
        )

    private fun disclosedHint(
        number: Int,
        id: String,
        text: String,
        revealed: Boolean,
    ) = DisclosedHintMother.random(HintNumberMother.of(number), HintIdMother.of(id), HintTextMother.of(text), revealed)

    data class Scenario(
        val exception: InvestigationException,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        private const val MEMBER_ID = "0d2b6f1e-4c3a-4b5e-8f7a-1a9c3e5d7b21"
        private const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        private const val CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        private const val OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        private const val HINT_1 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01"
        private const val HINT_2 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e03"
        private const val HINT_3 = "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e05"
        private const val ATTEMPTS_LEFT = 1
        private const val PATH = "/v1/api/investigations/$INVESTIGATION_ID?seat=lead"
        private val QUERY = FindInvestigationQuery(INVESTIGATION_ID, OWNER_ID)
        private val STARTED_AT = OffsetDateTime.parse("2026-11-28T09:00:00Z")
        private val ACCUSATION_STARTED_AT = OffsetDateTime.parse("2026-11-28T11:30:00Z")
        private val NOT_RAISED: Set<KClass<out InvestigationException>> =
            setOf(
                IntroNotFinished::class,
                InvestigationNotFinished::class,
                InvalidCharacterId::class,
                CharacterNotFound::class,
                CharacterAlreadyAccused::class,
                StageNotFinal::class,
                InvalidCaseId::class,
                InvalidStageId::class,
                InvalidHintId::class,
                InvalidDisplayCode::class,
                DisplayCodeGenerationExhausted::class,
                HintNotFound::class,
                HintOutOfOrder::class,
                StageNotCurrent::class,
                SolutionNotRevealed::class,
                NoNextStage::class,
                InvestigationAlreadyCanceled::class,
                InvestigationAlreadyFinished::class,
                TransitionDateBeforeCurrentStatus::class,
            )

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> {
            val caseId = CaseIdMother.random()
            return listOf(
                Scenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id"),
                Scenario(
                    InvestigationNotFound(InvestigationIdMother.random()),
                    HttpStatus.NOT_FOUND,
                    "INVESTIGATION_NOT_FOUND",
                    "Investigation not found",
                ),
                Scenario(CaseNotOwned(caseId, UserIdMother.random()), HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "Case not found"),
                Scenario(StageNotFound(caseId, StageIdMother.random()), HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Stage not found"),
                Scenario(CaseWithoutStages(caseId), HttpStatus.UNPROCESSABLE_CONTENT, "CASE_WITHOUT_STAGES", "Case has no stages"),
            )
        }
    }
}
