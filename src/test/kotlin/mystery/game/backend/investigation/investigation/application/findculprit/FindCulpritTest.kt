package mystery.game.backend.investigation.investigation.application.findculprit

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFinished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.ChallengeOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.StageContentOutlineMother
import mystery.game.backend.investigation.investigation.mother.WalkthroughTextMother
import mystery.game.backend.shared.fakes.FakeClock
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

class FindCulpritTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val clock = FakeClock()
    private val handler = FindCulpritQueryHandler(repository, caseRules, clock)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.random()
    private val lastStage = StageIdMother.random()
    private val ada = CharacterOutlineMother.random(id = CharacterIdMother.of("ada"))
    private val bob = CharacterOutlineMother.random(id = CharacterIdMother.of("bob"))
    private val walkthrough = WalkthroughTextMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        clock.resetFake()
        ownCase()
    }

    private fun ownCase() {
        caseRules.ownedBy(owner, caseId, CaseOutlineMother.ofStageIds(listOf(firstStage, lastStage)))
        caseRules.withCharacters(owner, caseId, listOf(ada, bob))
        caseRules.withCulprit(owner, caseId, ada.id)
        caseRules.withStageContent(
            owner,
            caseId,
            StageContentOutlineMother.random(
                id = lastStage,
                number = StageNumberMother.of(2),
                challenge = ChallengeOutlineMother.culpritSelection(walkthrough),
            ),
        )
    }

    private fun solvedWith(failures: Int): Investigation =
        store(
            InvestigationMother.finished(
                caseId = caseId,
                userId = owner,
                startedAt = now.minusDays(1),
                at = now,
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.of(failures)),
            ),
        )

    private fun ongoingWith(failures: Int): Investigation =
        store(
            InvestigationMother.ongoing(
                caseId = caseId,
                userId = owner,
                startedAt = now.minusDays(1),
                since = now.minusDays(1),
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.of(failures)),
            ),
        )

    private fun store(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun canceledWith(failures: Int): Investigation =
        store(
            InvestigationMother.canceled(
                caseId = caseId,
                userId = owner,
                startedAt = now.minusDays(1),
                at = now.minusHours(1),
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.of(failures)),
            ),
        )

    private suspend fun find(
        investigation: Investigation,
        userId: String = owner.value.toString(),
        at: OffsetDateTime = now,
    ): CulpritReveal {
        clock.willReturn(at)
        return handler.handle(FindCulpritQuery(investigation.id.value.toString(), userId))
    }

    @Test
    fun `once the attempts are exhausted the culprit and the walkthrough are revealed`() =
        runTest {
            val investigation = solvedWith(failures = 3)

            val reveal = find(investigation)

            assertEquals(CulpritReveal(ada, walkthrough), reveal)
        }

    @Test
    fun `revealing the culprit changes nothing in the investigation`() =
        runTest {
            val investigation = solvedWith(failures = 3)

            find(investigation)

            repository.assertContains(investigation)
            repository.assertCount(1)
        }

    @Test
    fun `an ongoing investigation with attempts left does not reveal the culprit`() =
        runTest {
            listOf(0, 1, 2).forEach { failures ->
                val investigation = ongoingWith(failures)

                assertFailsWith<InvestigationNotFinished> { find(investigation) }
            }
        }

    @Test
    fun `an investigation solved by the right accusation reveals the culprit and the walkthrough`() =
        runTest {
            listOf(0, 1, 2).forEach { failures ->
                val investigation = solvedWith(failures)

                assertEquals(CulpritReveal(ada, walkthrough), find(investigation))
            }
        }

    @Test
    fun `a canceled investigation is not found`() =
        runTest {
            val investigation = canceledWith(failures = 0)

            assertFailsWith<InvestigationNotFound> { find(investigation) }
        }

    @Test
    fun `the culprit is revealed until 15 minutes after the investigation finished`() =
        runTest {
            val investigation = solvedWith(failures = 3)

            assertEquals(CulpritReveal(ada, walkthrough), find(investigation, at = now.plusMinutes(14)))
            assertFailsWith<InvestigationNotFound> { find(investigation, at = now.plusMinutes(15)) }
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(FindCulpritQuery(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `the investigation of another owner is not found`() =
        runTest {
            val investigation = solvedWith(failures = 3)

            assertFailsWith<InvestigationNotFound> { find(investigation, UserIdMother.random().value.toString()) }
        }

    @Test
    fun `a case the owner no longer owns is rejected`() =
        runTest {
            val investigation = solvedWith(failures = 3)
            caseRules.resetFake()

            assertFailsWith<CaseNotOwned> { find(investigation) }
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(FindCulpritQuery("not-a-uuid", owner.value.toString())) }
        }

    @Test
    fun `an invalid owner id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(FindCulpritQuery(InvestigationIdMother.random().value.toString(), "not-a-uuid")) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            val investigation = solvedWith(failures = 3)
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { find(investigation) }
        }
}
