package mystery.game.backend.investigation.investigation.application.finish

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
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

class FinishInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val events = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val ids = FakeIdGenerator()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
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
    private val handler = FinishInvestigationCommandHandler(repository, recordEvents, clock, transactions)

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
    }

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun command(
        investigation: Investigation,
        userId: String = owner.value.toString(),
    ) = FinishInvestigationCommand(investigation.id.value.toString(), userId)

    private fun endedEvent(
        investigation: Investigation,
        sequence: SequenceNumber,
        at: OffsetDateTime = now,
    ) = InvestigationEvent.record(investigation.id, sequence, InvestigationEnded, at)

    @Test
    fun `the owner finishing an ongoing investigation marks it finished`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(investigation.finish(now))
            repository.assertCount(1)
        }

    @Test
    fun `finishing records exactly one investigation ended event with the next sequence`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(endedEvent(investigation, SequenceNumber.first().next()))
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `finishing the first event of an investigation records the first sequence`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertContains(endedEvent(investigation, SequenceNumber.first()))
        }

    @Test
    fun `finishing an already finished investigation again records nothing more`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            clock.willReturn(now, now, now.plusMinutes(5))

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(endedEvent(investigation, SequenceNumber.first()))
            repository.assertContains(investigation.finish(now))
        }

    @Test
    fun `finishing an investigation that was stored as finished is a no-op`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner))
            clock.willReturn(now)

            handler.handle(command(investigation))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `finishing a solved investigation marks it finished and records the investigation ended event`() =
        runTest {
            val investigation = stored(InvestigationMother.solved(userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(investigation.finish(now))
            repository.assertDoesNotContain(investigation)
            events.assertCount(1)
            events.assertContains(endedEvent(investigation, SequenceNumber.first()))
        }

    @Test
    fun `another user cannot finish the investigation and nothing is recorded`() =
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
                handler.handle(FinishInvestigationCommand(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
        }

    @Test
    fun `a canceled investigation cannot be finished and nothing is recorded`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `finishing before the current status date is rejected and nothing is recorded`() =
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
                handler.handle(FinishInvestigationCommand("not-a-uuid", owner.value.toString()))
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
    fun `a failure recording the event propagates`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner, startedAt = now.minusDays(1), since = now.minusDays(1)))
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }
}
