package mystery.game.backend.investigation.investigation.application.abandon

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import mystery.game.backend.shared.observability.RecordedMetrics

class AbandonInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val events = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val ids = FakeIdGenerator()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val phones = FakePhoneRepository()
    private val metrics = RecordedMetrics()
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
    private val handler = AbandonInvestigationCommandHandler(repository, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        ids.resetFake()
        allocator.resetFake()
        clock.resetFake()
        phones.resetFake()
        transactions.resetFake()
        metrics.reset()
    }

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun command(
        investigation: Investigation,
        userId: String = owner.value.toString(),
    ) = AbandonInvestigationCommand(investigation.id.value.toString(), userId)

    private fun canceledEvent(
        investigation: Investigation,
        sequence: SequenceNumber,
        at: OffsetDateTime = now,
    ) = InvestigationEvent.record(investigation.id, sequence, InvestigationCanceled, at)

    @Test
    fun `the owner abandoning an ongoing investigation cancels it`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(investigation.abandon(now))
            repository.assertDoesNotContain(investigation)
            repository.assertCount(1)
            metrics.assertRecorded(
                "mystery.investigations.abandoned",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "abandoned-at" to now.toString(),
            )
        }

    @Test
    fun `abandoning records exactly one investigation canceled event with the next sequence`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(canceledEvent(investigation, SequenceNumber.first().next()))
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `abandoning the first event of an investigation records the first sequence`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertContains(canceledEvent(investigation, SequenceNumber.first()))
        }

    @Test
    fun `abandoning releases the active slot of the owner for the case`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(owner, investigation.caseId)))
        }

    @Test
    fun `abandoning an investigation again changes nothing and records no second event`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now, now.plusMinutes(5))

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(canceledEvent(investigation, SequenceNumber.first()))
            repository.assertContains(investigation.abandon(now))
        }

    @Test
    fun `abandoning an investigation stored as canceled is a no-op`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            handler.handle(command(investigation))

            repository.assertContains(investigation)
            events.assertEmpty()
            metrics.assertNothingRecorded()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot be abandoned and nothing is recorded`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot abandon the investigation and nothing is recorded`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(command(investigation, UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(AbandonInvestigationCommand(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `abandoning before the current status date is rejected and nothing is recorded`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(2), since = now.minusDays(1)))
            clock.willReturn(now.minusDays(1).minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> {
                handler.handle(AbandonInvestigationCommand("not-a-uuid", owner.value.toString()))
            }

            events.assertEmpty()
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            repository.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an abandon whose transaction fails to commit counts nothing`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            transactions.failOnCommitWith(IllegalStateException("commit failed"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `a failure recording the event propagates`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
            metrics.assertNothingRecorded()
        }
}
