package mystery.game.backend.investigation.investigation.application.create

import mystery.game.backend.investigation.investigation.domain.StageHints

import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother

import mystery.game.backend.shared.id.InvestigationId
import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult.Created
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult.Existing
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeCodeGenerator
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.board.fakes.FakeBoardRepository
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.observability.RecordedMetrics

class CreateInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val codeGenerator = FakeCodeGenerator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val caseRules = FakeCaseRules()
    private val phoneRepository = FakePhoneRepository()
    private val boardRepository = FakeBoardRepository()
    private val transactions = FakeTransactionRunner()
    private val metrics = RecordedMetrics()
    private val handler =
        CreateInvestigationCommandHandler(
            repository,
            codeGenerator,
            idGenerator,
            caseRules,
            clock,
            transactions,
            OpenPhoneCommandHandler(phoneRepository),
            OpenBoardCommandHandler(boardRepository),
            metrics.investigations,
        )

    private val caseId = CaseIdMother.random()
    private val userId = UserIdMother.random()
    private val outline = CaseOutlineMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val command = CreateInvestigationCommand(caseId.value.toString(), userId.value.toString())
    private val newId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        codeGenerator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        caseRules.resetFake()
        phoneRepository.resetFake()
        boardRepository.resetFake()
        transactions.resetFake()
        metrics.reset()
        caseRules.ownedBy(userId, caseId, outline)
        caseRules.withCaseReference(userId, caseId, caseReference)
    }

    private fun declareNewInvestigation(vararg codes: String) {
        codeGenerator.willReturn(codes.map(DisplayCodeMother::of))
        idGenerator.generateIds(newId)
        clock.willReturn(now)
    }

    @Test
    fun `creating an investigation persists an ongoing one at the intro of the case with no hints`() =
        runTest {
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            val expected =
                Investigation.start(
                    InvestigationId.from(newId),
                    caseId,
                    userId,
                    DisplayCodeMother.of("12345678"),
                    outline.intro,
                    now,
                )
            assertEquals(Created(expected), result)
            assertEquals(Ongoing(now), result.investigation.status)
            assertEquals(Progress(outline.intro.id, StageHints.none(), HintCount.zero(), FailedAccusationsMother.none(), IntroPhaseMother.notStarted()), result.investigation.progress)
            repository.assertContains(expected)
        }

    @Test
    fun `creating an investigation counts it as started`() =
        runTest {
            declareNewInvestigation("12345678")

            handler.handle(command)

            metrics.assertRecorded(
                "mystery.investigations.started",
                "investigation-id" to newId.toString(),
                "user-id" to userId.value.toString(),
                "case-reference" to caseReference.value,
            )
        }

    @Test
    fun `an investigation whose transaction fails to commit is not counted as started`() =
        runTest {
            declareNewInvestigation("12345678")
            transactions.failOnCommitWith(IllegalStateException("commit failed"))

            assertFailsWith<IllegalStateException> { handler.handle(command) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `creating an investigation holds no hints until the intro is finished, then the hints of the first stage only`() =
        runTest {
            val firstHints = StageHintsMother.consecutive(3)
            val first = StageOutlineMother.random(number = StageNumberMother.of(1), hints = firstHints)
            val second = StageOutlineMother.random(number = StageNumberMother.of(2), hints = StageHintsMother.consecutive(2))
            caseRules.ownedBy(userId, caseId, CaseOutlineMother.random(listOf(second, first)))
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertEquals(StageHints.none(), result.investigation.progress.stageHints)
            assertEquals(firstHints, result.investigation.finishIntro(CaseOutlineMother.random(listOf(second, first)), now).progress.stageHints)
            repository.assertContains(result.investigation)
        }

    @Test
    fun `creating an investigation moves to the stage with the lowest number once the intro is finished even when the outline lists it later`() =
        runTest {
            val lowest = StageOutlineMother.random(number = StageNumberMother.of(1))
            val unordered = CaseOutlineMother.random(listOf(StageOutlineMother.random(number = StageNumberMother.of(2)), lowest))
            caseRules.ownedBy(userId, caseId, unordered)
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertEquals(unordered.intro.id, result.investigation.progress.currentStage)
            assertEquals(lowest.id, result.investigation.finishIntro(unordered, now).progress.currentStage)
        }

    @Test
    fun `creating again for the same user and case returns the existing investigation without a new code or id`() =
        runTest {
            declareNewInvestigation("12345678", "87654321")
            val first = handler.handle(command)
            clock.resetFake()

            val second = handler.handle(command)

            assertIs<Existing>(second)
            assertEquals(first.investigation, second.investigation)
            assertEquals(DisplayCodeMother.of("12345678"), second.investigation.displayCode)
            repository.assertContains(first.investigation)
            codeGenerator.assertCodesLeft(1)
        }

    @Test
    fun `creating again does not add a second investigation`() =
        runTest {
            declareNewInvestigation("12345678")
            val first = handler.handle(command)

            handler.handle(command)

            repository.assertCount(1)
            repository.assertContains(first.investigation)
        }

    @Test
    fun `a canceled investigation does not block a new one`() =
        runTest {
            val canceled = InvestigationMother.canceled(caseId = caseId, userId = userId)
            repository.save(canceled)
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertIs<Created>(result)
            repository.assertContains(result.investigation)
            repository.assertContains(canceled)
        }

    @Test
    fun `a finished investigation does not block a new one`() =
        runTest {
            val finished = InvestigationMother.finished(caseId = caseId, userId = userId)
            repository.save(finished)
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertIs<Created>(result)
            repository.assertContains(result.investigation)
            repository.assertContains(finished)
        }

    @Test
    fun `an active investigation for another case does not block a new one`() =
        runTest {
            val other = InvestigationMother.ongoing(userId = userId)
            repository.save(other)
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertIs<Created>(result)
            repository.assertContains(result.investigation)
            repository.assertContains(other)
        }

    @Test
    fun `an active investigation of another user does not block a new one`() =
        runTest {
            val other = InvestigationMother.ongoing(caseId = caseId)
            repository.save(other)
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            assertIs<Created>(result)
            repository.assertContains(result.investigation)
            repository.assertContains(other)
        }

    @Test
    fun `a display code already in use is regenerated`() =
        runTest {
            val taken = InvestigationMother.ongoing(displayCode = DisplayCodeMother.of("11111111"))
            repository.save(taken)
            declareNewInvestigation("11111111", "22222222")

            val result = handler.handle(command)

            assertIs<Created>(result)
            assertEquals(DisplayCodeMother.of("22222222"), result.investigation.displayCode)
            repository.assertContains(result.investigation)
        }

    @Test
    fun `a display code held by a finished investigation is also regenerated`() =
        runTest {
            val taken = InvestigationMother.finished(displayCode = DisplayCodeMother.of("11111111"))
            repository.save(taken)
            declareNewInvestigation("11111111", "22222222")

            val result = handler.handle(command)

            assertEquals(DisplayCodeMother.of("22222222"), result.investigation.displayCode)
        }

    @Test
    fun `five display code collisions fail with generation exhausted and persist nothing new`() =
        runTest {
            val taken = InvestigationMother.ongoing(displayCode = DisplayCodeMother.of("11111111"))
            repository.save(taken)
            declareNewInvestigation("11111111", "11111111", "11111111", "11111111", "11111111", "22222222")

            assertFailsWith<DisplayCodeGenerationExhausted> { handler.handle(command) }

            repository.assertContains(taken)
            repository.assertDoesNotContainId(InvestigationId.from(newId))
        }

    @Test
    fun `four collisions followed by a free code still succeeds`() =
        runTest {
            val taken = InvestigationMother.ongoing(displayCode = DisplayCodeMother.of("11111111"))
            repository.save(taken)
            declareNewInvestigation("11111111", "11111111", "11111111", "11111111", "22222222")

            val result = handler.handle(command)

            assertEquals(DisplayCodeMother.of("22222222"), result.investigation.displayCode)
        }

    @Test
    fun `a case the user does not own is rejected and nothing is persisted`() =
        runTest {
            val stranger = CreateInvestigationCommand(CaseIdMother.random().value.toString(), userId.value.toString())
            declareNewInvestigation("12345678")

            assertFailsWith<CaseNotOwned> { handler.handle(stranger) }

            repository.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `an existing active investigation is returned without asking the case`() =
        runTest {
            val active = InvestigationMother.ongoing(caseId = caseId, userId = userId)
            repository.save(active)
            caseRules.resetFake()

            assertEquals(Existing(active), handler.handle(command))
            metrics.assertNothingRecorded()
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(CreateInvestigationCommand("not-a-uuid", userId.value.toString())) }

            repository.assertEmpty()
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(CreateInvestigationCommand(caseId.value.toString(), " ")) }

            repository.assertEmpty()
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            declareNewInvestigation("12345678")
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }

    @Test
    fun `a save failure after successful lookups bubbles up and nothing is persisted`() =
        runTest {
            declareNewInvestigation("12345678")
            val failure = IllegalStateException("write failed")
            repository.shouldFailOnSaveWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }

    @Test
    fun `a created investigation also gets an empty phone, saved in one transaction`() =
        runTest {
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            phoneRepository.assertContains(PhoneMother.open(result.investigation.id))
            phoneRepository.assertCount(1)
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an existing investigation opens no new phone and runs no transaction`() =
        runTest {
            val active = InvestigationMother.ongoing(caseId = caseId, userId = userId)
            repository.save(active)

            assertEquals(Existing(active), handler.handle(command))

            phoneRepository.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a rejected case opens no phone and runs no transaction`() =
        runTest {
            val stranger = CreateInvestigationCommand(CaseIdMother.random().value.toString(), userId.value.toString())
            declareNewInvestigation("12345678")

            assertFailsWith<CaseNotOwned> { handler.handle(stranger) }

            phoneRepository.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a phone repository failure bubbles up and no phone is stored`() =
        runTest {
            declareNewInvestigation("12345678")
            val failure = IllegalStateException("phone write failed")
            phoneRepository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command) }

            assertEquals(failure, thrown)
            phoneRepository.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a created investigation also gets an empty board`() =
        runTest {
            declareNewInvestigation("12345678")

            val result = handler.handle(command)

            boardRepository.assertContains(BoardMother.open(result.investigation.id))
            boardRepository.assertCount(1)
        }

    @Test
    fun `an existing investigation opens no new board`() =
        runTest {
            val active = InvestigationMother.ongoing(caseId = caseId, userId = userId)
            repository.save(active)

            assertEquals(Existing(active), handler.handle(command))

            boardRepository.assertEmpty()
        }

    @Test
    fun `a board repository failure bubbles up and no board is stored`() =
        runTest {
            declareNewInvestigation("12345678")
            val failure = IllegalStateException("board write failed")
            boardRepository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command) }

            assertEquals(failure, thrown)
            boardRepository.assertEmpty()
        }
}
