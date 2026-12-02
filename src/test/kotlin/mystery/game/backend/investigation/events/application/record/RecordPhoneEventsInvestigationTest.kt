package mystery.game.backend.investigation.events.application.record

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.CharacterNameMother
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.EventDelayMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertFailsWith

class RecordPhoneEventsInvestigationTest {
    private val repository = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val handler =
        RecordInvestigationEventsCommandHandler(repository, delayedEvents, investigations, allocator, idGenerator, clock, transactions)

    private val investigationId = InvestigationIdMother.random()
    private val rawInvestigationId = investigationId.value.toString()
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        delayedEvents.resetFake()
        investigations.resetFake()
        allocator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    private val adaSender = PhoneSenderToRecord.Known("ada", "Ada")
    private val adaPhoneSender = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"))

    private fun text(
        id: String,
        delay: Long = 0,
        text: String = "text of $id",
        investigation: String = rawInvestigationId,
    ) = RecordPhoneMessageReceived(investigation, id, delay, adaSender, PhoneContentToRecord.Text(text))

    private fun call(
        id: String,
        delay: Long = 0,
        recording: String = "recordings/$id.mp3",
        caller: PhoneSenderToRecord = adaSender,
    ) = RecordPhoneCallReceived(rawInvestigationId, id, delay, caller, recording)

    private fun textPayload(
        id: String,
        text: String = "text of $id",
    ): InvestigationEventPayload =
        InvestigationEventPayloadMother.phoneMessageReceived(
            PhoneEventIdMother.of(id),
            adaPhoneSender,
            PhoneMessageContentMother.text(MessageTextMother.of(text)),
        )

    private fun callPayload(id: String): InvestigationEventPayload =
        InvestigationEventPayloadMother.phoneCallReceived(PhoneEventIdMother.of(id), adaPhoneSender, MediaKeyMother.of("recordings/$id.mp3"))

    private fun recorded(
        payload: InvestigationEventPayload,
        sequence: Long,
    ) = InvestigationEvent.record(investigationId, SequenceNumber.createOrElse(sequence) { error("bad sequence") }, payload, now)

    private fun scheduled(
        id: UUID,
        payload: InvestigationEventPayload,
        seconds: Long,
        batchIndex: Long = 0,
    ) = DelayedEvent.schedule(
        DelayedEventIdMother.of(id.toString()),
        investigationId,
        owner,
        payload,
        EventDelayMother.of(seconds),
        now.plusNanos(batchIndex * 1_000_000),
    )

    @Test
    fun `an event and an immediate phone message get consecutive sequences in list order`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(RecordStageUnlocked(rawInvestigationId, "stage-a"), text("m1")),
                ownerRaw,
            )

            repository.assertCount(2)
            repository.assertContains(recorded(InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("stage-a")), 1))
            repository.assertContains(recorded(textPayload("m1"), 2))
            delayedEvents.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an immediate phone message is recorded with the next sequence after the existing events`() =
        runTest {
            allocator.startAfter(investigationId, SequenceNumber.first())
            clock.willReturn(now)

            handler.handle(listOf(text("m1")), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(recorded(textPayload("m1"), 2))
        }

    @Test
    fun `a delayed call is saved with its visibility date payload and owner and nothing is recorded`() =
        runTest {
            val delayedId = UUID.randomUUID()
            idGenerator.generateIds(delayedId)
            clock.willReturn(now)

            handler.handle(listOf(call("c1", delay = 45)), ownerRaw)

            delayedEvents.assertCount(1)
            delayedEvents.assertContains(scheduled(delayedId, callPayload("c1"), 45))
            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `immediate and delayed events of one list are split and the delayed ones keep their batch index`() =
        runTest {
            val first = UUID.randomUUID()
            val second = UUID.randomUUID()
            idGenerator.generateIds(first, second)
            clock.willReturn(now)

            handler.handle(listOf(text("late", delay = 10), text("now"), text("later", delay = 20)), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(recorded(textPayload("now"), 1))
            delayedEvents.assertCount(2)
            delayedEvents.assertContains(scheduled(first, textPayload("late"), 10, batchIndex = 0))
            delayedEvents.assertContains(scheduled(second, textPayload("later"), 20, batchIndex = 1))
        }

    @Test
    fun `delayed events sharing a delay are scheduled one millisecond apart in the given order whatever their ids`() =
        runTest {
            val first = UUID.fromString("ffffffff-0000-0000-0000-000000000001")
            val second = UUID.fromString("00000000-0000-0000-0000-000000000002")
            val third = UUID.fromString("88888888-0000-0000-0000-000000000003")
            idGenerator.generateIds(first, second, third)
            clock.willReturn(now)

            handler.handle(listOf(text("a", delay = 30), text("b", delay = 30), call("c", delay = 30)), ownerRaw)

            delayedEvents.assertCount(3)
            delayedEvents.assertContains(scheduled(first, textPayload("a"), 30, batchIndex = 0))
            delayedEvents.assertContains(scheduled(second, textPayload("b"), 30, batchIndex = 1))
            delayedEvents.assertContains(scheduled(third, callPayload("c"), 30, batchIndex = 2))
        }

    @Test
    fun `several immediate phone events are recorded in the given order`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(text("a"), call("b"), text("c")), ownerRaw)

            repository.assertCount(3)
            repository.assertContains(recorded(textPayload("a"), 1))
            repository.assertContains(recorded(callPayload("b"), 2))
            repository.assertContains(recorded(textPayload("c"), 3))
            allocator.assertLastAllocated(investigationId, SequenceNumber.createOrElse(3) { error("bad sequence") })
        }

    @Test
    fun `text image and voice note messages from known and unknown senders are recorded`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(
                    RecordPhoneMessageReceived(rawInvestigationId, "text", 0, adaSender, PhoneContentToRecord.Text("hello")),
                    RecordPhoneMessageReceived(rawInvestigationId, "image", 0, PhoneSenderToRecord.Unknown("Blocked number"), PhoneContentToRecord.Image("media/picture.png")),
                    RecordPhoneMessageReceived(rawInvestigationId, "voice", 0, adaSender, PhoneContentToRecord.VoiceNote("media/voice.mp3")),
                ),
                ownerRaw,
            )

            repository.assertCount(3)
            repository.assertContains(recorded(textPayload("text", "hello"), 1))
            repository.assertContains(
                recorded(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        PhoneEventIdMother.of("image"),
                        PhoneSenderMother.unknown(SenderLabelMother.of("Blocked number")),
                        PhoneMessageContentMother.image(MediaKeyMother.of("media/picture.png")),
                    ),
                    2,
                ),
            )
            repository.assertContains(
                recorded(
                    InvestigationEventPayloadMother.phoneMessageReceived(
                        PhoneEventIdMother.of("voice"),
                        adaPhoneSender,
                        PhoneMessageContentMother.voiceNote(MediaKeyMother.of("media/voice.mp3")),
                    ),
                    3,
                ),
            )
        }

    @Test
    fun `a call from a known and from an unknown caller is recorded`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(call("known"), call("unknown", caller = PhoneSenderToRecord.Unknown("Private number"))), ownerRaw)

            repository.assertCount(2)
            repository.assertContains(recorded(callPayload("known"), 1))
            repository.assertContains(
                recorded(
                    InvestigationEventPayloadMother.phoneCallReceived(
                        PhoneEventIdMother.of("unknown"),
                        PhoneSenderMother.unknown(SenderLabelMother.of("Private number")),
                        MediaKeyMother.of("recordings/unknown.mp3"),
                    ),
                    2,
                ),
            )
        }

    @Test
    fun `phone content from the case that is invalid fails loudly and stores nothing`() =
        runTest {
            val invalid =
                listOf(
                    text(" "),
                    text("a", delay = -1),
                    text("a", text = " "),
                    RecordPhoneMessageReceived(rawInvestigationId, "a", 0, PhoneSenderToRecord.Known(" ", "Ada"), PhoneContentToRecord.Text("hi")),
                    RecordPhoneMessageReceived(rawInvestigationId, "a", 0, PhoneSenderToRecord.Known("ada", " "), PhoneContentToRecord.Text("hi")),
                    RecordPhoneMessageReceived(rawInvestigationId, "a", 0, PhoneSenderToRecord.Unknown(" "), PhoneContentToRecord.Text("hi")),
                    RecordPhoneMessageReceived(rawInvestigationId, "a", 0, adaSender, PhoneContentToRecord.Image("../secret.png")),
                    RecordPhoneMessageReceived(rawInvestigationId, "a", 0, adaSender, PhoneContentToRecord.VoiceNote(" ")),
                    call("a", recording = "folder//call.mp3"),
                    call("a", delay = -5),
                )

            invalid.forEach { command ->
                clock.resetFake()
                clock.willReturn(now)
                assertFailsWith<IllegalStateException>("Expected a failure for $command") { handler.handle(listOf(command), ownerRaw) }
            }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
        }

    @Test
    fun `an unknown investigation is rejected for an immediate phone message`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(text("a", investigation = InvestigationIdMother.random().value.toString())), ownerRaw)
            }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
        }

    @Test
    fun `an unknown investigation is rejected when the batch has only delayed events`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(text("a", delay = 5, investigation = InvestigationIdMother.random().value.toString())), ownerRaw)
            }

            delayedEvents.assertEmpty()
            repository.assertEmpty()
        }

    @Test
    fun `an investigation of another user is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(text("a"), text("b", delay = 5)), UserIdMother.random().value.toString())
            }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(listOf(text("a", investigation = "not-a-uuid")), ownerRaw) }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(listOf(text("a")), "not-a-uuid") }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a failure scheduling a delayed event propagates`() =
        runTest {
            idGenerator.willReturnRandomIds()
            clock.willReturn(now)
            delayedEvents.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a", delay = 5)), ownerRaw) }

            delayedEvents.assertEmpty()
        }

    @Test
    fun `a failure recording an immediate phone event propagates and nothing is stored`() =
        runTest {
            clock.willReturn(now)
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a")), ownerRaw) }

            repository.assertEmpty()
        }

    @Test
    fun `an investigation repository failure propagates and nothing is stored`() =
        runTest {
            investigations.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a"), text("b", delay = 5)), ownerRaw) }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
        }
}
