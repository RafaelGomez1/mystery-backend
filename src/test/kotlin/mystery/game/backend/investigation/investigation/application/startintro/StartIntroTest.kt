package mystery.game.backend.investigation.investigation.application.startintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.IntroStarted
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.observability.RecordedMetrics
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother

class StartIntroTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val metrics = RecordedMetrics()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            FakeDelayedEventRepository(),
            repository,
            allocator,
            FakeIdGenerator(),
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(FakePhoneRepository(), clock),
        )
    private val handler = StartIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val outline = CaseOutlineMother.ofStageIds(listOf(StageIdMother.random(), StageIdMother.random()))
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        metrics.reset()
        caseRules.ownedBy(owner, caseId, outline)
        caseRules.withCaseReference(owner, caseId, caseReference)
    }

    private fun newInvestigation(): Investigation =
        Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5)).also {
            repository.elements[it.id] = it
        }

    private fun command(
        investigation: Investigation,
        ownerId: String = owner.value.toString(),
    ) = StartIntroCommand(investigation.id.value.toString(), ownerId)

    private fun willTick() = clock.willReturn(now, now, now, now, now, now)

    private fun introStartedEvent(investigation: Investigation) =
        InvestigationEvent.record(investigation.id, SequenceNumber.first(), IntroStarted, now)

    @Test
    fun `a new investigation is on the intro and has not started it`() {
        val investigation = newInvestigation()

        assertEquals(outline.intro.id, investigation.progress.currentStage)
        assertEquals(IntroPhase.NotStarted, investigation.progress.intro)
    }

    @Test
    fun `starting the intro moves it to started and records introStarted once`() =
        runTest {
            val investigation = newInvestigation()
            willTick()

            handler.handle(command(investigation))

            assertEquals(IntroPhase.Started(now), repository.elements.getValue(investigation.id).progress.intro)
            events.assertCount(1)
            events.assertContains(introStartedEvent(investigation))
        }

    @Test
    fun `starting the intro twice records nothing the second time`() =
        runTest {
            val investigation = newInvestigation()
            willTick()

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first())
            assertEquals(IntroPhase.Started(now), repository.elements.getValue(investigation.id).progress.intro)
        }

    @Test
    fun `starting the intro counts it once`() =
        runTest {
            val investigation = newInvestigation()
            willTick()

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            metrics.assertRecorded(
                "mystery.investigations.intro-started",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
            )
        }

    @Test
    fun `a user who does not own the investigation cannot start the intro`() =
        runTest {
            val investigation = newInvestigation()
            willTick()

            assertFailsWith<InvestigationNotFound> { handler.handle(command(investigation, UserIdMother.random().value.toString())) }

            assertEquals(IntroPhase.NotStarted, repository.elements.getValue(investigation.id).progress.intro)
            events.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            val investigation = newInvestigation()
            repository.resetFake()

            assertFailsWith<InvestigationNotFound> { handler.handle(command(investigation)) }
        }

    @Test
    fun `a canceled investigation cannot start the intro`() =
        runTest {
            val investigation = InvestigationMother.canceled(caseId = caseId, userId = owner, startedAt = now, at = now, progress = ProgressMother.random(intro = IntroPhase.NotStarted))
            repository.elements[investigation.id] = investigation
            willTick()

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a finished investigation cannot start the intro`() =
        runTest {
            val investigation = InvestigationMother.finished(caseId = caseId, userId = owner, startedAt = now, at = now, progress = ProgressMother.random(intro = IntroPhase.NotStarted))
            repository.elements[investigation.id] = investigation
            willTick()

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and the intro is not counted`() =
        runTest {
            val investigation = newInvestigation()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            willTick()

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `malformed ids are rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(StartIntroCommand("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(StartIntroCommand(InvestigationIdMother.random().value.toString(), "nope")) }
        }
}
