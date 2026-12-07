package mystery.game.backend.investigation.investigation.application.startaccusation

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.AccusationPhaseMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StartAccusationTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val delayedEvents = FakeDelayedEventRepository()
    private val ids = FakeIdGenerator()
    private val phones = FakePhoneRepository()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            repository,
            allocator,
            ids,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val handler = StartAccusationCommandHandler(repository, caseRules, recordEvents, clock, transactions)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val lastStage = StageIdMother.of("stage-2")
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, lastStage))
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val startedAt = now.minusDays(1)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        delayedEvents.resetFake()
        ids.resetFake()
        phones.resetFake()
        caseRules.ownedBy(owner, caseId, outline)
    }

    private fun progress(currentStage: StageId = lastStage) =
        ProgressMother.random(currentStage = currentStage, stageHints = outline.stage(currentStage)!!.hints)

    private fun ongoing(progress: Progress = progress()): Investigation =
        stored(InvestigationMother.ongoing(userId = owner, caseId = caseId, startedAt = startedAt, since = startedAt, progress = progress))

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun withProgress(
        investigation: Investigation,
        progress: Progress,
    ) = Investigation.restore(
        investigation.id,
        investigation.caseId,
        investigation.userId,
        investigation.displayCode,
        investigation.startedAt,
        investigation.status,
        progress,
    )

    private fun command(
        investigation: Investigation,
        userId: String = owner.value.toString(),
    ) = StartAccusationCommand(investigation.id.value.toString(), userId)

    private fun startedEvent(
        investigation: Investigation,
        sequence: SequenceNumber = SequenceNumber.first(),
    ) = InvestigationEvent.record(investigation.id, sequence, AccusationStarted, now)

    @Test
    fun `starting the accusation on the last stage stores the date and keeps everything else`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(withProgress(investigation, investigation.progress.copy(accusation = AccusationPhaseMother.started(now))))
            repository.assertCount(1)
        }

    @Test
    fun `starting the accusation records one accusation started event for the display only`() =
        runTest {
            val investigation = ongoing()
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            val expected = startedEvent(investigation, SequenceNumber.first().next())
            events.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.payload.audience())
            assertEquals("accusation.started", expected.payload.type().value)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `starting the accusation a second time saves and records nothing more and keeps the first date`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now.plusHours(1), now.plusHours(1))

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(startedEvent(investigation))
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first())
            repository.assertContains(withProgress(investigation, investigation.progress.copy(accusation = AccusationPhaseMother.started(now))))
        }

    @Test
    fun `an accusation already started leaves the investigation as it was and records nothing`() =
        runTest {
            val investigation = ongoing(ProgressMother.random(lastStage, outline.stage(lastStage)!!.hints, accusation = AccusationPhaseMother.started(startedAt)))
            clock.willReturn(now)

            handler.handle(command(investigation))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `starting the accusation before the last stage is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing(progress(firstStage))
            clock.willReturn(now)

            assertFailsWith<StageNotFinal> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot start the accusation`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress()))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation cannot start the accusation`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress()))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(StartAccusationCommand(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot start the accusation and nothing changes`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvestigationNotFound> { handler.handle(command(investigation, UserIdMother.random().value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an investigation of a case the user does not own is rejected and nothing is recorded`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = progress()))
            clock.willReturn(now)

            assertFailsWith<CaseNotOwned> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `starting before the current status date is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected and no transaction runs`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidInvestigationId> { handler.handle(StartAccusationCommand("not-a-uuid", owner.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and no transaction runs`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, userId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and no event is stored`() =
        runTest {
            val investigation = ongoing()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }
}
