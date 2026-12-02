package mystery.game.backend.investigation.events.application.promotedelayed

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.PhoneContentToRecord
import mystery.game.backend.investigation.events.application.record.PhoneSenderToRecord
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordPhoneMessageReceived
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertFailsWith

class PromoteDueDelayedEventsTest {
    private val delayedEvents = FakeDelayedEventRepository()
    private val repository = FakeInvestigationEventRepository()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val handler =
        PromoteDueDelayedEventsCommandHandler(delayedEvents, repository, investigations, allocator, idGenerator, clock, transactions)
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(repository, delayedEvents, investigations, allocator, idGenerator, clock, transactions)

    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        delayedEvents.resetFake()
        repository.resetFake()
        investigations.resetFake()
        allocator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    private fun command(id: InvestigationId = investigationId) = PromoteDueDelayedEventsCommand(id.value.toString())

    private fun pending(
        visibleAt: OffsetDateTime,
        payload: InvestigationEventPayload = InvestigationEventPayloadMother.hintRevealed(),
        investigation: InvestigationId = investigationId,
        ownerId: UserId = owner,
        id: UUID = UUID.randomUUID(),
    ): DelayedEvent =
        DelayedEventMother
            .random(DelayedEventIdMother.of(id.toString()), investigation, ownerId, payload, visibleAt)
            .also { delayedEvents.elements[it.id] = it }

    private fun recorded(
        payload: InvestigationEventPayload,
        sequence: Long,
        at: OffsetDateTime = now,
    ) = InvestigationEvent.record(investigationId, SequenceNumber.createOrElse(sequence) { error("bad sequence") }, payload, at)

    private fun store(investigation: Investigation) {
        investigations.elements[investigation.id] = investigation
    }

    @Test
    fun `nothing happens before the visibility date`() =
        runTest {
            val row = pending(now.plusSeconds(1))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertContains(row)
            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a due phone event is recorded with the next sequence and the row is deleted`() =
        runTest {
            val payload = InvestigationEventPayloadMother.hintRevealed()
            val row = pending(now.minusSeconds(5), payload)
            allocator.startAfter(investigationId, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command())

            repository.assertCount(1)
            repository.assertContains(recorded(payload, 2))
            delayedEvents.assertDoesNotContain(row)
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a row exactly at its visibility date is due`() =
        runTest {
            val payload = InvestigationEventPayloadMother.stageUnlocked()
            pending(now, payload)
            clock.willReturn(now, now)

            handler.handle(command())

            repository.assertContains(recorded(payload, 1))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a phone event payload is promoted like any other payload`() =
        runTest {
            val payload = InvestigationEventPayloadMother.phoneCallReceived()
            pending(now.minusSeconds(1), payload)
            clock.willReturn(now, now)

            handler.handle(command())

            repository.assertContains(recorded(payload, 1))
        }

    @Test
    fun `promoting twice records the event only once`() =
        runTest {
            val payload = InvestigationEventPayloadMother.hintRevealed()
            pending(now.minusSeconds(5), payload)
            clock.willReturn(now, now, now)

            handler.handle(command())
            handler.handle(command())

            repository.assertCount(1)
            repository.assertContains(recorded(payload, 1))
            delayedEvents.assertEmpty()
            allocator.assertLastAllocated(investigationId, SequenceNumber.first())
        }

    @Test
    fun `due rows are promoted ordered by visibility date then id whatever the saving order`() =
        runTest {
            val early = InvestigationEventPayloadMother.hintRevealed()
            val middleA = InvestigationEventPayloadMother.hintRevealed()
            val middleB = InvestigationEventPayloadMother.hintRevealed()
            val late = InvestigationEventPayloadMother.hintRevealed()
            pending(now.minusSeconds(10), late)
            pending(now.minusSeconds(60), middleB, id = UUID.fromString("00000000-0000-0000-0000-000000000002"))
            pending(now.minusSeconds(120), early)
            pending(now.minusSeconds(60), middleA, id = UUID.fromString("00000000-0000-0000-0000-000000000001"))
            clock.willReturn(now, now, now, now, now)

            handler.handle(command())

            repository.assertCount(4)
            repository.assertContains(recorded(early, 1))
            repository.assertContains(recorded(middleA, 2))
            repository.assertContains(recorded(middleB, 3))
            repository.assertContains(recorded(late, 4))
        }

    @Test
    fun `one run promotes at most one full page and the next run takes the rest`() =
        runTest {
            val payloads = (1..101).map { InvestigationEventPayloadMother.hintRevealed() }
            payloads.forEachIndexed { index, payload -> pending(now.minusSeconds(1000L - index), payload) }
            clock.willReturn(*Array(101 + 2) { now })

            handler.handle(command())

            repository.assertCount(100)
            delayedEvents.assertCount(1)
            repository.assertContains(recorded(payloads.first(), 1))
            repository.assertContains(recorded(payloads[99], 100))

            handler.handle(command())

            repository.assertCount(101)
            repository.assertContains(recorded(payloads.last(), 101))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `rows of other investigations are left untouched`() =
        runTest {
            val other = InvestigationIdMother.random()
            val otherRow = pending(now.minusSeconds(5), investigation = other)
            val ownRow = pending(now.minusSeconds(5))
            clock.willReturn(now, now)

            handler.handle(command())

            delayedEvents.assertContains(otherRow)
            delayedEvents.assertDoesNotContain(ownRow)
            delayedEvents.assertCount(1)
            repository.assertCount(1)
            allocator.assertLastAllocated(investigationId, SequenceNumber.first())
        }

    @Test
    fun `a finished investigation only loses its due rows`() =
        runTest {
            store(InvestigationMother.finished(id = investigationId, userId = owner))
            val row = pending(now.minusSeconds(5))
            val future = pending(now.plusSeconds(60))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertDoesNotContain(row)
            delayedEvents.assertContains(future)
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation only loses its due rows`() =
        runTest {
            store(InvestigationMother.canceled(id = investigationId, userId = owner))
            val row = pending(now.minusSeconds(5))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertDoesNotContain(row)
            delayedEvents.assertEmpty()
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown investigation only loses its due rows`() =
        runTest {
            val unknown = InvestigationIdMother.random()
            val row = pending(now.minusSeconds(5), investigation = unknown)
            clock.willReturn(now)

            handler.handle(command(unknown))

            delayedEvents.assertDoesNotContain(row)
            delayedEvents.assertEmpty()
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a promoted event gets a higher sequence than the events recorded while it was pending`() =
        runTest {
            val promoted = InvestigationEventPayloadMother.hintRevealed()
            val immediate =
                RecordPhoneMessageReceived(investigationId.value.toString(), "now", 0, PhoneSenderToRecord.Unknown("caller"), PhoneContentToRecord.Text("hello"))
            val pendingRow = pending(now.plusSeconds(30), promoted)
            clock.willReturn(now, now)
            recordEvents.handle(listOf(immediate), owner.value.toString())
            handler.handle(command())
            delayedEvents.assertContains(pendingRow)
            repository.assertCount(1)
            clock.willReturn(now.plusSeconds(31), now.plusSeconds(31))

            handler.handle(command())

            repository.assertCount(2)
            repository.assertContains(
                recorded(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        PhoneEventIdMother.of("now"),
                        PhoneSenderMother.unknown(SenderLabelMother.of("caller")),
                        PhoneMessageContentMother.text(MessageTextMother.of("hello")),
                    ),
                    1,
                ),
            )
            repository.assertContains(recorded(promoted, 2, now.plusSeconds(31)))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a batch of equal delay phone events is promoted in authoring order whatever their ids`() =
        runTest {
            idGenerator.generateIds(
                UUID.fromString("ffffffff-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),
                UUID.fromString("88888888-0000-0000-0000-000000000003"),
            )
            fun message(id: String) =
                RecordPhoneMessageReceived(investigationId.value.toString(), id, 30, PhoneSenderToRecord.Unknown("caller"), PhoneContentToRecord.Text("text of $id"))

            fun payload(id: String) =
                InvestigationEventPayloadMother.phoneMessageReceived(
                    PhoneEventIdMother.of(id),
                    PhoneSenderMother.unknown(SenderLabelMother.of("caller")),
                    PhoneMessageContentMother.text(MessageTextMother.of("text of $id")),
                )
            val later = now.plusSeconds(31)
            clock.willReturn(now)
            recordEvents.handle(listOf(message("a"), message("b"), message("c")), owner.value.toString())
            clock.willReturn(later, later, later, later)

            handler.handle(command())

            repository.assertCount(3)
            repository.assertContains(recorded(payload("a"), 1, later))
            repository.assertContains(recorded(payload("b"), 2, later))
            repository.assertContains(recorded(payload("c"), 3, later))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            val row = pending(now.minusSeconds(5))

            assertFailsWith<InvalidInvestigationId> { handler.handle(PromoteDueDelayedEventsCommand("not-a-uuid")) }

            delayedEvents.assertContains(row)
            repository.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a failure searching the rows propagates and nothing is recorded`() =
        runTest {
            pending(now.minusSeconds(5))
            clock.willReturn(now)
            delayedEvents.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }

            repository.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates`() =
        runTest {
            pending(now.minusSeconds(5))
            clock.willReturn(now, now)
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }

            repository.assertEmpty()
        }
}
