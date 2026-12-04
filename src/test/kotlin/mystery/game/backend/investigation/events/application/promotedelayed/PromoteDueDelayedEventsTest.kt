package mystery.game.backend.investigation.events.application.promotedelayed

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.PhoneContentToRecord
import mystery.game.backend.investigation.events.application.record.PhoneSenderToRecord
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordPhoneMessageReceived
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.InvestigationNotice
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.CharacterNameMother
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneSender as StoredPhoneSender
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.CharacterIdMother as StoredCharacterIdMother
import mystery.game.backend.investigation.phone.mother.CharacterNameMother as StoredCharacterNameMother
import mystery.game.backend.investigation.phone.mother.MediaKeyMother as StoredMediaKeyMother
import mystery.game.backend.investigation.phone.mother.MessageContentMother as StoredMessageContentMother
import mystery.game.backend.investigation.phone.mother.MessageTextMother as StoredMessageTextMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother as StoredEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother as StoredPhoneEventIdMother
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.mother.PhoneSenderMother as StoredPhoneSenderMother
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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PromoteDueDelayedEventsTest {
    private val delayedEvents = FakeDelayedEventRepository()
    private val repository = FakeInvestigationEventRepository()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val phones = FakePhoneRepository()
    private val receivePhoneEntry = ReceivePhoneEntryCommandHandler(phones, clock)
    private val handler =
        PromoteDueDelayedEventsCommandHandler(
            delayedEvents,
            repository,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            receivePhoneEntry,
        )
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            repository,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            receivePhoneEntry,
        )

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
        phones.resetFake()
        phones.elements[investigationId] = PhoneMother.open(investigationId)
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    private fun command(id: InvestigationId = investigationId) = PromoteDueDelayedEventsCommand(id.value.toString())

    private fun pending(
        visibleAt: OffsetDateTime,
        payload: InvestigationNotice = InvestigationEventPayloadMother.hintRevealed(),
        investigation: InvestigationId = investigationId,
        ownerId: UserId = owner,
        id: UUID = UUID.randomUUID(),
    ): DelayedEvent = pendingContent(visibleAt, EventContentMother.notice(payload), investigation, ownerId, id)

    private fun pendingContent(
        visibleAt: OffsetDateTime,
        content: EventContent,
        investigation: InvestigationId = investigationId,
        ownerId: UserId = owner,
        id: UUID = UUID.randomUUID(),
    ): DelayedEvent =
        DelayedEventMother
            .random(DelayedEventIdMother.of(id.toString()), investigation, ownerId, content, visibleAt)
            .also { delayedEvents.elements[it.id] = it }

    private val adaPhoneSender = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"))
    private val adaStoredSender: StoredPhoneSender =
        StoredPhoneSenderMother.known(StoredCharacterIdMother.of("ada"), StoredCharacterNameMother.of("Ada"))

    private fun messageContent(
        id: String,
        text: String = "text of $id",
    ): EventContent =
        EventContentMother.phoneMessage(PhoneEventIdMother.of(id), adaPhoneSender, PhoneMessageContentMother.text(MessageTextMother.of(text)))

    private fun callContent(id: String): EventContent =
        EventContentMother.phoneCall(PhoneEventIdMother.of(id), adaPhoneSender, MediaKeyMother.of("recordings/$id.mp3"))

    private fun messageAnnouncement(
        id: String,
    ): InvestigationEventPayload = InvestigationEventPayloadMother.phoneMessageReceived(PhoneEventIdMother.of(id))

    private fun callAnnouncement(
        id: String,
    ): InvestigationEventPayload = InvestigationEventPayloadMother.phoneCallReceived(PhoneEventIdMother.of(id))

    private fun storedMessage(
        id: String,
        number: Int,
        at: OffsetDateTime = now,
        text: String = "text of $id",
    ): PhoneEntry =
        PhoneEntryMother.random(
            StoredPhoneEventIdMother.of(id),
            StoredEntryNumberMother.of(number),
            PhoneEntryContentMother.message(adaStoredSender, StoredMessageContentMother.text(StoredMessageTextMother.of(text))),
            at,
        )

    private fun storedCall(
        id: String,
        number: Int,
        at: OffsetDateTime = now,
    ): PhoneEntry =
        PhoneEntryMother.random(
            StoredPhoneEventIdMother.of(id),
            StoredEntryNumberMother.of(number),
            PhoneEntryContentMother.call(adaStoredSender, StoredMediaKeyMother.of("recordings/$id.mp3")),
            at,
        )

    private fun phoneWith(vararg entries: PhoneEntry): Phone = PhoneMother.random(investigationId, entries.toList())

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
    fun `a delayed phone message does nothing visible before it is due`() =
        runTest {
            val row = pendingContent(now.plusSeconds(30), messageContent("m1"))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertContains(row)
            phones.assertContains(PhoneMother.open(investigationId))
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a due phone message stores its entry and records a lean event together and the row is deleted`() =
        runTest {
            pendingContent(now.minusSeconds(1), messageContent("m1", "hello"))
            clock.willReturn(now, now, now)

            handler.handle(command())

            phones.assertContains(phoneWith(storedMessage("m1", 1, text = "hello")))
            repository.assertCount(1)
            repository.assertContains(recorded(messageAnnouncement("m1"), 1))
            delayedEvents.assertEmpty()
            transactions.assertRanTimes(2)
        }

    @Test
    fun `a due phone call stores its entry and records a lean event together`() =
        runTest {
            pendingContent(now.minusSeconds(1), callContent("c1"))
            clock.willReturn(now, now, now)

            handler.handle(command())

            phones.assertContains(phoneWith(storedCall("c1", 1)))
            repository.assertCount(1)
            repository.assertContains(recorded(callAnnouncement("c1"), 1))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a promoted phone entry is dated at the promotion and numbered after the entries already there`() =
        runTest {
            phones.elements[investigationId] = phoneWith(storedMessage("old", 1, now.minusDays(1)), storedCall("older", 2, now.minusDays(1)))
            pendingContent(now.minusSeconds(1), messageContent("m1"))
            clock.willReturn(now, now, now)

            handler.handle(command())

            phones.assertContains(phoneWith(storedMessage("old", 1, now.minusDays(1)), storedCall("older", 2, now.minusDays(1)), storedMessage("m1", 3)))
            repository.assertContains(recorded(messageAnnouncement("m1"), 1))
        }

    @Test
    fun `promoting the same phone event twice yields one entry and one event`() =
        runTest {
            pendingContent(now.minusSeconds(5), messageContent("m1"))
            clock.willReturn(now, now, now, now)

            handler.handle(command())
            handler.handle(command())

            phones.assertContains(phoneWith(storedMessage("m1", 1)))
            repository.assertCount(1)
            repository.assertContains(recorded(messageAnnouncement("m1"), 1))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `two pending rows of the same phone event yield one entry and two lean events`() =
        runTest {
            pendingContent(now.minusSeconds(10), messageContent("m1", "first"))
            pendingContent(now.minusSeconds(5), messageContent("m1", "second"))
            clock.willReturn(now, now, now, now, now)

            handler.handle(command())

            phones.assertContains(phoneWith(storedMessage("m1", 1, text = "first")))
            repository.assertCount(2)
            repository.assertContains(recorded(messageAnnouncement("m1"), 1))
            repository.assertContains(recorded(messageAnnouncement("m1"), 2))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a phone event already stored keeps its entry and is announced when its delayed row is promoted`() =
        runTest {
            phones.elements[investigationId] = phoneWith(storedMessage("m1", 1, now.minusDays(1)))
            pendingContent(now.minusSeconds(5), messageContent("m1"))
            clock.willReturn(now, now, now)

            handler.handle(command())

            phones.assertContains(phoneWith(storedMessage("m1", 1, now.minusDays(1))))
            repository.assertCount(1)
            repository.assertContains(recorded(messageAnnouncement("m1"), 1))
            delayedEvents.assertEmpty()
        }

    @Test
    fun `a due phone event of a solved investigation is still promoted`() =
        runTest {
            store(InvestigationMother.solved(id = investigationId, userId = owner))
            val payload = InvestigationEventPayloadMother.hintRevealed()
            val row = pending(now.minusSeconds(5), payload)
            allocator.startAfter(investigationId, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command())

            repository.assertContains(recorded(payload, 2))
            delayedEvents.assertDoesNotContain(row)
        }

    @Test
    fun `a due phone event of a finished investigation creates neither an entry nor an event`() =
        runTest {
            store(InvestigationMother.finished(id = investigationId, userId = owner))
            val row = pendingContent(now.minusSeconds(5), messageContent("m1"))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertDoesNotContain(row)
            phones.assertContains(PhoneMother.open(investigationId))
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a due phone call of a canceled investigation creates neither an entry nor an event`() =
        runTest {
            store(InvestigationMother.canceled(id = investigationId, userId = owner))
            pendingContent(now.minusSeconds(5), callContent("c1"))
            clock.willReturn(now)

            handler.handle(command())

            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
            repository.assertEmpty()
        }

    @Test
    fun `a failure storing the phone entry propagates and no event is recorded`() =
        runTest {
            pendingContent(now.minusSeconds(5), messageContent("m1"))
            clock.willReturn(now, now)
            val failure = IllegalStateException("database down")
            phones.shouldFailWith(failure)

            assertEquals(failure, assertFailsWith<IllegalStateException> { handler.handle(command()) })

            phones.assertContains(PhoneMother.open(investigationId))
            repository.assertEmpty()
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
            clock.willReturn(now, now, now)
            recordEvents.handle(listOf(immediate), owner.value.toString())
            handler.handle(command())
            delayedEvents.assertContains(pendingRow)
            repository.assertCount(1)
            clock.willReturn(now.plusSeconds(31), now.plusSeconds(31))

            handler.handle(command())

            repository.assertCount(2)
            repository.assertContains(
                recorded(
                    messageAnnouncement("now"),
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

            fun payload(id: String) = messageAnnouncement(id)

            val later = now.plusSeconds(31)
            clock.willReturn(now)
            recordEvents.handle(listOf(message("a"), message("b"), message("c")), owner.value.toString())
            clock.willReturn(*Array(1 + 3 * 2) { later })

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
