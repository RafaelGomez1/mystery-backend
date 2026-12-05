package mystery.game.backend.investigation.investigation.application.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.mother.DisclosedChallengeMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.investigation.investigation.domain.StageContentOutline
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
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
import mystery.game.backend.investigation.investigation.mother.StageTitleMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FindInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val handler = FindInvestigationQueryHandler(repository, caseRules)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.random()
    private val secondStage = StageIdMother.random()
    private val hintA = HintOutlineMother.random()
    private val hintB = HintOutlineMother.random()
    private val hintC = HintOutlineMother.random()
    private val otherStageHint = HintOutlineMother.random()
    private val question = ChallengeOutlineMother.question()
    private val culpritSelection = ChallengeOutlineMother.culpritSelection()
    private val now = OffsetDateTime.parse("2026-01-01T10:00:00Z")

    private val firstContent =
        StageContentOutlineMother.random(
            id = firstStage,
            number = StageNumberMother.of(1),
            title = StageTitleMother.of("Arrival"),
            challenge = question,
            hints = listOf(hintA, hintB, hintC),
        )
    private val secondContent =
        StageContentOutlineMother.random(
            id = secondStage,
            number = StageNumberMother.of(2),
            title = StageTitleMother.of("Accusation"),
            challenge = culpritSelection,
            hints = listOf(otherStageHint),
        )

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
    }

    private fun ongoingAt(
        stage: StageId,
        revealedHints: Set<RevealedHint> = emptySet(),
        revealedSolutions: Set<StageId> = emptySet(),
    ): Investigation =
        InvestigationMother.ongoing(
            caseId = caseId,
            userId = owner,
            startedAt = now,
            since = now,
            progress = ProgressMother.random(stage, HintCountMother.of(0), revealedHints, revealedSolutions),
        )

    private fun givenCase(vararg contents: StageContentOutline) {
        caseRules.ownedBy(owner, caseId, CaseOutlineMother.ofStageIds(contents.map { it.id }))
        contents.forEach { caseRules.withStageContent(owner, caseId, it) }
    }

    private fun store(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private suspend fun find(investigation: Investigation) =
        handler.handle(FindInvestigationQuery(investigation.id.value.toString(), owner.value.toString()))

    @Test
    fun `a fresh investigation shows the stage title challenge and total stages without hints or solution`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(firstStage))

            val state = find(investigation)

            assertEquals(investigation.id, state.id)
            assertEquals(caseId, state.caseId)
            assertEquals(now, state.startedAt)
            assertEquals(firstStage, state.stage.id)
            assertEquals(StageNumberMother.of(1), state.stage.number)
            assertEquals(firstContent.title, state.stage.title)
            assertEquals(DisclosedChallengeMother.question(question.text), state.stage.challenge)
            assertEquals(emptyList(), state.stage.revealedHints)
            assertEquals(2, state.totalStages)
            assertEquals(HintCountMother.of(0), state.hintsUsed)
        }

    @Test
    fun `a revealed hint appears with its text`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(firstStage).revealHint(firstStage, hintB.id, now))

            val state = find(investigation)

            assertEquals(listOf(hintB), state.stage.revealedHints)
            assertEquals(HintCountMother.of(1), state.hintsUsed)
        }

    @Test
    fun `an unrevealed hint stays hidden while another is revealed`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(ongoingAt(firstStage).revealHint(firstStage, hintA.id, now))

            val hints = find(investigation).stage.revealedHints

            assertEquals(listOf(hintA), hints)
            assertEquals(false, hintB in hints || hintC in hints)
        }

    @Test
    fun `revealed hints keep the case order whatever the reveal order`() =
        runTest {
            givenCase(firstContent)
            val investigation =
                store(
                    ongoingAt(firstStage)
                        .revealHint(firstStage, hintC.id, now)
                        .revealHint(firstStage, hintA.id, now)
                        .revealHint(firstStage, hintB.id, now),
                )

            val state = find(investigation)

            assertEquals(listOf(hintA, hintB, hintC), state.stage.revealedHints)
            assertEquals(HintCountMother.of(3), state.hintsUsed)
        }

    @Test
    fun `a hint revealed on another stage never appears`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation =
                store(
                    ongoingAt(
                        secondStage,
                        revealedHints = setOf(RevealedHint(firstStage, hintA.id), RevealedHint(firstStage, otherStageHint.id)),
                    ),
                )

            val state = find(investigation)

            assertEquals(secondStage, state.stage.id)
            assertEquals(emptyList(), state.stage.revealedHints)
        }

    @Test
    fun `the solution of a question stage appears only after it is revealed`() =
        runTest {
            givenCase(firstContent)
            val hidden = store(ongoingAt(firstStage))
            val revealed = store(ongoingAt(firstStage, revealedSolutions = setOf(firstStage)))

            assertEquals(DisclosedChallengeMother.question(question.text), find(hidden).stage.challenge)
            assertEquals(DisclosedChallengeMother.question(question.text, question.solution), find(revealed).stage.challenge)
        }

    @Test
    fun `the walkthrough of a culprit selection stage appears only after it is revealed`() =
        runTest {
            givenCase(secondContent)
            val hidden = store(ongoingAt(secondStage))
            val revealed = store(ongoingAt(secondStage, revealedSolutions = setOf(secondStage)))

            assertEquals(DisclosedChallengeMother.culpritSelection(), find(hidden).stage.challenge)
            assertEquals(DisclosedChallengeMother.culpritSelection(culpritSelection.walkthrough), find(revealed).stage.challenge)
        }

    @Test
    fun `a solution revealed on another stage does not show on the current stage`() =
        runTest {
            givenCase(firstContent, secondContent)
            val investigation = store(ongoingAt(secondStage, revealedSolutions = setOf(firstStage)))

            assertEquals(DisclosedChallengeMother.culpritSelection(), find(investigation).stage.challenge)
        }

    @Test
    fun `the status of an ongoing investigation is returned`() =
        runTest {
            givenCase(firstContent)
            val investigation = store(ongoingAt(firstStage))

            assertEquals(InvestigationStatusMother.ongoing(now), find(investigation).status)
        }

    @Test
    fun `the status of a solved investigation is returned`() =
        runTest {
            givenCase(secondContent)
            val investigation =
                store(
                    InvestigationMother.solved(
                        caseId = caseId,
                        userId = owner,
                        at = now,
                        startedAt = now,
                        progress = ProgressMother.random(currentStage = secondStage),
                    ),
                )

            assertEquals(InvestigationStatusMother.solved(now), find(investigation).status)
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
                        progress = ProgressMother.random(secondStage, HintCountMother.of(0), emptySet(), setOf(secondStage)),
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
}
