package mystery.game.backend.investigation.investigation.application.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.mother.DisclosedChallengeMother
import mystery.game.backend.investigation.investigation.domain.DisclosedHint
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.HintOutline
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.StageHints
import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.investigation.investigation.domain.StageContentOutline
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.domain.AccusationPhase
import mystery.game.backend.investigation.investigation.mother.AccusationPhaseMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.ChallengeOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.InvestigationStatusMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.StageContentOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageTitleMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FindInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val clock = FakeClock()
    private val handler = FindInvestigationQueryHandler(repository, caseRules, clock)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.random()
    private val secondStage = StageIdMother.random()
    private val hintA = HintOutlineMother.random(number = HintNumberMother.of(1))
    private val hintB = HintOutlineMother.random(number = HintNumberMother.of(2))
    private val hintC = HintOutlineMother.random(number = HintNumberMother.of(3))
    private val otherStageHint = HintOutlineMother.random(number = HintNumberMother.of(1))
    private val firstHints = StageHintsMother.of(listOf(hintC, hintA, hintB))
    private val secondHints = StageHintsMother.of(listOf(otherStageHint))
    private val question = ChallengeOutlineMother.question()
    private val culpritSelection = ChallengeOutlineMother.culpritSelection()
    private val now = OffsetDateTime.parse("2026-01-01T10:00:00Z")

    private val firstContent =
        StageContentOutlineMother.random(
            id = firstStage,
            number = StageNumberMother.of(1),
            title = StageTitleMother.of("Arrival"),
            challenge = question,
        )
    private val secondContent =
        StageContentOutlineMother.random(
            id = secondStage,
            number = StageNumberMother.of(2),
            title = StageTitleMother.of("Accusation"),
            challenge = culpritSelection,
        )

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        clock.resetFake()
    }

    private fun ongoingAt(
        stage: StageId,
        stageHints: StageHints = firstHints,
        revealedHints: Set<RevealedHint> = emptySet(),
        revealedSolutions: Set<StageId> = emptySet(),
    ): Investigation =
        InvestigationMother.ongoing(
            caseId = caseId,
            userId = owner,
            startedAt = now,
            since = now,
            progress = ProgressMother.random(stage, stageHints, HintCountMother.of(0), revealedHints, revealedSolutions),
        )

    private fun givenCase(vararg contents: StageContentOutline) {
        caseRules.ownedBy(owner, caseId, CaseOutlineMother.ofStageIds(contents.map { it.id }))
        contents.forEach { caseRules.withStageContent(owner, caseId, it) }
    }

    private fun store(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun disclosed(
        hint: HintOutline,
        revealed: Boolean,
    ) = DisclosedHint(hint.number, hint.id, hint.text, revealed)

    private fun InvestigationState.challenge(): DisclosedStage.Challenge = stage as DisclosedStage.Challenge

    private suspend fun find(
        investigation: Investigation,
        at: OffsetDateTime = now,
    ): InvestigationState {
        clock.willReturn(at)
        return handler.handle(FindInvestigationQuery(investigation.id.value.toString(), owner.value.toString()))
    }

    @Test
    fun `a fresh investigation shows the stage title challenge and total stages with every hint unrevealed and no solution`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(firstStage))

            val state = find(investigation)

            assertEquals(investigation.id, state.id)
            assertEquals(caseId, state.caseId)
            assertEquals(now, state.startedAt)
            assertEquals(firstStage, state.stage.id)
            assertEquals(StageNumberMother.of(1), state.challenge().number)
            assertEquals(firstContent.title, state.stage.title)
            assertEquals(DisclosedChallengeMother.question(question.text), state.challenge().challenge)
            assertEquals(listOf(disclosed(hintA, false), disclosed(hintB, false), disclosed(hintC, false)), state.challenge().hints)
            assertEquals(2, state.totalStages)
            assertEquals(HintCountMother.of(0), state.hintsUsed)
        }

    @Test
    fun `a revealed hint is flagged revealed with its number and text`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(firstStage).revealHint(firstStage, hintA.id, now))

            val state = find(investigation)

            assertEquals(disclosed(hintA, true), state.challenge().hints.first())
            assertEquals(HintCountMother.of(1), state.hintsUsed)
        }

    @Test
    fun `an unrevealed hint is still listed but not flagged while another is revealed`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(ongoingAt(firstStage).revealHint(firstStage, hintA.id, now))

            val hints = find(investigation).challenge().hints

            assertEquals(listOf(disclosed(hintA, true), disclosed(hintB, false), disclosed(hintC, false)), hints)
        }

    @Test
    fun `hints are listed in number order and every revealed one is flagged`() =
        runTest {
            givenCase(firstContent)
            val investigation =
                store(
                    ongoingAt(firstStage)
                        .revealHint(firstStage, hintA.id, now)
                        .revealHint(firstStage, hintB.id, now)
                        .revealHint(firstStage, hintC.id, now),
                )

            val state = find(investigation)

            assertEquals(listOf(disclosed(hintA, true), disclosed(hintB, true), disclosed(hintC, true)), state.challenge().hints)
            assertEquals(HintCountMother.of(3), state.hintsUsed)
        }

    @Test
    fun `a hint revealed on another stage is never flagged on the current stage`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation =
                store(
                    ongoingAt(
                        secondStage,
                        secondHints,
                        revealedHints = setOf(RevealedHint(firstStage, hintA.id), RevealedHint(firstStage, otherStageHint.id)),
                    ),
                )

            val state = find(investigation)

            assertEquals(secondStage, state.stage.id)
            assertEquals(listOf(disclosed(otherStageHint, false)), state.challenge().hints)
        }

    @Test
    fun `the solution of a question stage appears only after it is revealed`() =
        runTest {
            givenCase(firstContent)
            val hidden = store(ongoingAt(firstStage))
            val revealed = store(ongoingAt(firstStage, revealedSolutions = setOf(firstStage)))

            assertEquals(DisclosedChallengeMother.question(question.text), find(hidden).challenge().challenge)
            assertEquals(DisclosedChallengeMother.question(question.text, question.solution, question.walkthrough), find(revealed).challenge().challenge)
        }

    @Test
    fun `the walkthrough of a culprit selection stage appears only after it is revealed`() =
        runTest {
            givenCase(secondContent)
            val hidden = store(ongoingAt(secondStage, secondHints))
            val revealed = store(ongoingAt(secondStage, secondHints, revealedSolutions = setOf(secondStage)))

            assertEquals(DisclosedChallengeMother.culpritSelection(), find(hidden).challenge().challenge)
            assertEquals(DisclosedChallengeMother.culpritSelection(culpritSelection.walkthrough), find(revealed).challenge().challenge)
        }

    @Test
    fun `a solution revealed on another stage does not show on the current stage`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(secondStage, secondHints, revealedSolutions = setOf(firstStage)))

            assertEquals(DisclosedChallengeMother.culpritSelection(), find(investigation).challenge().challenge)
        }

    @Test
    fun `the status of an ongoing investigation is returned`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(ongoingAt(firstStage))

            assertEquals(InvestigationStatusMother.ongoing(now), find(investigation).status)
        }

    @Test
    fun `the status of a finished investigation is returned`() =
        runTest {
            givenCase(secondContent)
            val investigation =
                store(
                    InvestigationMother.finished(
                        caseId = caseId,
                        userId = owner,
                        at = now,
                        startedAt = now,
                        progress = ProgressMother.random(currentStage = secondStage, stageHints = secondHints),
                    ),
                )

            assertEquals(InvestigationStatusMother.finished(now), find(investigation).status)
        }

    private fun finishedAt(at: OffsetDateTime) =
        store(
            InvestigationMother.finished(
                caseId = caseId,
                userId = owner,
                at = at,
                startedAt = now,
                progress = ProgressMother.random(currentStage = secondStage, stageHints = secondHints),
            ),
        )

    @Test
    fun `a finished investigation is still readable just before fifteen minutes after it finished`() =
        runTest {
            givenCase(secondContent)
            val investigation = finishedAt(now.plusHours(1))

            val state = find(investigation, at = now.plusHours(1).plusMinutes(14).plusSeconds(59))

            assertEquals(InvestigationStatusMother.finished(now.plusHours(1)), state.status)
        }

    @Test
    fun `a finished investigation is not found exactly fifteen minutes after it finished`() =
        runTest {
            givenCase(secondContent)
            val investigation = finishedAt(now.plusHours(1))

            assertFailsWith<InvestigationNotFound> { find(investigation, at = now.plusHours(1).plusMinutes(15)) }
        }

    @Test
    fun `a canceled investigation is not found`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(InvestigationMother.canceled(caseId = caseId, userId = owner, startedAt = now, at = now))

            assertFailsWith<InvestigationNotFound> { find(investigation) }
        }

    @Test
    fun `the result exposes neither the display code nor the owner nor the culprit`() =
        runTest {
            val culprit = CharacterIdMother.random()
            val displayCode = DisplayCodeMother.random()
            caseRules.withCulprit(owner, caseId, culprit)
            givenCase(secondContent)
            val investigation =
                store(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        displayCode = displayCode,
                        startedAt = now,
                        since = now,
                        progress = ProgressMother.random(secondStage, secondHints, HintCountMother.of(0), emptySet(), setOf(secondStage)),
                    ),
                )

            val text = find(investigation).toString()

            assertEquals(false, text.contains(displayCode.value))
            assertEquals(false, text.contains(owner.value.toString()))
            assertEquals(false, text.contains(culprit.value))
        }

    @Test
    fun `the accusation attempts left go from three to none as failed accusations accumulate`() =
        runTest {
            givenCase(secondContent)

            val attemptsLeft =
                (0..3).map { failures ->
                    val investigation =
                        store(
                            InvestigationMother.ongoing(
                                caseId = caseId,
                                userId = owner,
                                startedAt = now,
                                since = now,
                                progress = ProgressMother.random(currentStage = secondStage, failedAccusations = FailedAccusationsMother.of(failures)),
                            ),
                        )
                    find(investigation).accusationAttemptsLeft.value
                }

            assertEquals(listOf(3, 2, 1, 0), attemptsLeft)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(FindInvestigationQuery("nope", owner.value.toString())) }
        }

    @Test
    fun `an invalid owner id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(FindInvestigationQuery(InvestigationIdMother.random().value.toString(), "nope")) }
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            givenCase(firstContent)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(FindInvestigationQuery(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `the investigation of another owner is not found`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(InvestigationMother.ongoing(caseId = caseId, userId = UserIdMother.random(), progress = ProgressMother.random(currentStage = firstStage)))

            assertFailsWith<InvestigationNotFound> { find(investigation) }
        }

    @Test
    fun `a case the owner no longer owns is rejected`() =
        runTest {
            val investigation = store(ongoingAt(firstStage))

            assertFailsWith<CaseNotOwned> { find(investigation) }
        }

    @Test
    fun `a current stage missing from the case is rejected`() =
        runTest {
            caseRules.ownedBy(owner, caseId, CaseOutlineMother.ofStageIds(listOf(firstStage)))
            val investigation = store(ongoingAt(firstStage))

            assertFailsWith<StageNotFound> { find(investigation) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> {
                handler.handle(FindInvestigationQuery(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `the accusation phase and the accused characters are returned`() =
        runTest {
            givenCase(secondContent)
            val startedAt = now.plusMinutes(5)
            val ada = CharacterIdMother.of("ada")
            val bob = CharacterIdMother.of("bob")
            val investigation =
                store(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        startedAt = now,
                        since = now,
                        progress =
                            ProgressMother.random(
                                currentStage = secondStage,
                                failedAccusations = FailedAccusationsMother.of(2),
                                accusation = AccusationPhaseMother.started(startedAt),
                                accusedCharacters = listOf(bob, ada),
                            ),
                    ),
                )

            val state = find(investigation, startedAt)

            assertEquals(AccusationPhase.Started(startedAt), state.accusation)
            assertEquals(listOf(bob, ada), state.accusedCharacters)
        }

    @Test
    fun `a fresh investigation has not started the accusation and accused nobody`() =
        runTest {
            givenCase(firstContent, secondContent)

            val state = find(store(ongoingAt(firstStage)))

            assertEquals(AccusationPhase.NotStarted, state.accusation)
            assertEquals(emptyList(), state.accusedCharacters)
        }

    @Test
    fun `the first stage of a multi stage case is not the last one`() =
        runTest {
            givenCase(firstContent, secondContent)

            assertFalse(find(store(ongoingAt(firstStage))).challenge().isLast)
        }

    @Test
    fun `the last stage of a multi stage case is the last one`() =
        runTest {
            givenCase(firstContent, secondContent)

            assertTrue(find(store(ongoingAt(secondStage, secondHints))).challenge().isLast)
        }

    @Test
    fun `the only stage of a single stage case is the last one`() =
        runTest {
            givenCase(firstContent)

            assertTrue(find(store(ongoingAt(firstStage))).challenge().isLast)
        }

    @Test
    fun `after unlocking the next stage the disclosed stage is the last one`() =
        runTest {
            val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage))
            givenCase(firstContent, secondContent)
            val unlocked = store(ongoingAt(firstStage, revealedSolutions = setOf(firstStage)).unlockStage(firstStage, outline, now))

            val state = find(unlocked)

            assertEquals(secondStage, state.stage.id)
            assertTrue(state.challenge().isLast)
        }
}
