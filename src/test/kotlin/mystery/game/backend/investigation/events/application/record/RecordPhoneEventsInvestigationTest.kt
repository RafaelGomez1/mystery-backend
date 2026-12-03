package mystery.game.backend.investigation.events.application.record

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.EventContent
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
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.EventDelayMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother
import mystery.game.backend.investigation.events.mother.MessageTextMother
import mystery.game.backend.investigation.events.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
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
import mystery.game.backend.investigation.phone.mother.SenderLabelMother as StoredSenderLabelMother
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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RecordPhoneEventsInvestigationTest {
    private val repository = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val phones = FakePhoneRepository()
    private val handler =
        RecordInvestigationEventsCommandHandler(
            repository,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )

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
        phones.resetFake()
        phones.elements[investigationId] = PhoneMother.open(investigationId)
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    private val adaSender = PhoneSenderToRecord.Known("ada", "Ada")
    private val adaPhoneSender = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"))
    private val adaStoredSender: StoredPhoneSender =
        StoredPhoneSenderMother.known(StoredCharacterIdMother.of("ada"), StoredCharacterNameMother.of("Ada"))

    private fun clockForRecording(phoneEntries: Int = 0) = clock.willReturn(*Array(1 + phoneEntries) { now })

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

    private fun textContent(
        id: String,
        text: String = "text of $id",
    ): EventContent =
        EventContentMother.phoneMessage(PhoneEventIdMother.of(id), adaPhoneSender, PhoneMessageContentMother.text(MessageTextMother.of(text)))

    private fun callContent(id: String): EventContent =
        EventContentMother.phoneCall(PhoneEventIdMother.of(id), adaPhoneSender, MediaKeyMother.of("recordings/$id.mp3"))

    private fun textAnnouncement(
        id: String,
        entryNumber: Int,
    ): InvestigationEventPayload = InvestigationEventPayloadMother.phoneMessageReceived(PhoneEventIdMother.of(id), PhoneEntryNumberMother.of(entryNumber))

    private fun callAnnouncement(
        id: String,
        entryNumber: Int,
    ): InvestigationEventPayload = InvestigationEventPayloadMother.phoneCallReceived(PhoneEventIdMother.of(id), PhoneEntryNumberMother.of(entryNumber))

    private fun storedEntry(
        id: String,
        number: Int,
        content: PhoneEntryContent,
    ): PhoneEntry = PhoneEntryMother.random(StoredPhoneEventIdMother.of(id), StoredEntryNumberMother.of(number), content, now)

    private fun storedText(
        id: String,
        number: Int,
        text: String = "text of $id",
    ): PhoneEntry =
        storedEntry(id, number, PhoneEntryContentMother.message(adaStoredSender, StoredMessageContentMother.text(StoredMessageTextMother.of(text))))

    private fun storedCall(
        id: String,
        number: Int,
    ): PhoneEntry = storedEntry(id, number, PhoneEntryContentMother.call(adaStoredSender, StoredMediaKeyMother.of("recordings/$id.mp3")))

    private fun phoneWith(vararg entries: PhoneEntry): Phone = PhoneMother.random(investigationId, entries.toList())

    private fun recorded(
        payload: InvestigationEventPayload,
        sequence: Long,
    ) = InvestigationEvent.record(investigationId, SequenceNumber.createOrElse(sequence) { error("bad sequence") }, payload, now)

    private fun scheduled(
        id: UUID,
        payload: EventContent,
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
            clockForRecording(1)

            handler.handle(listOf(RecordStageUnlocked(rawInvestigationId, "stage-a"), text("m1")), ownerRaw)

            repository.assertCount(2)
            repository.assertContains(recorded(InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("stage-a")), 1))
            repository.assertContains(recorded(textAnnouncement("m1", 1), 2))
            delayedEvents.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an immediate phone message is stored in the phone and announced by a lean event`() =
        runTest {
            clockForRecording(1)

            handler.handle(listOf(text("m1", text = "hello")), ownerRaw)

            phones.assertCount(1)
            phones.assertContains(phoneWith(storedText("m1", 1, "hello")))
            repository.assertCount(1)
            repository.assertContains(recorded(textAnnouncement("m1", 1), 1))
        }

    @Test
    fun `an immediate phone message is recorded with the next sequence after the existing events`() =
        runTest {
            allocator.startAfter(investigationId, SequenceNumber.first())
            clockForRecording(1)

            handler.handle(listOf(text("m1")), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(recorded(textAnnouncement("m1", 1), 2))
        }

    @Test
    fun `entry numbers count phone entries only while sequences count every event`() =
        runTest {
            clockForRecording(2)

            handler.handle(
                listOf(RecordStageUnlocked(rawInvestigationId, "stage-a"), text("a"), RecordInvestigationEnded(rawInvestigationId), call("b")),
                ownerRaw,
            )

            repository.assertCount(4)
            repository.assertContains(recorded(textAnnouncement("a", 1), 2))
            repository.assertContains(recorded(callAnnouncement("b", 2), 4))
            phones.assertContains(phoneWith(storedText("a", 1), storedCall("b", 2)))
        }

    @Test
    fun `the phone entry and its event run inside the same single transaction`() =
        runTest {
            clockForRecording(2)

            handler.handle(listOf(text("a"), call("b")), ownerRaw)

            transactions.assertRanTimes(1)
            phones.assertContains(phoneWith(storedText("a", 1), storedCall("b", 2)))
            repository.assertCount(2)
        }

    @Test
    fun `a delayed call is scheduled with its full content and neither an entry nor an event exists yet`() =
        runTest {
            val delayedId = UUID.randomUUID()
            idGenerator.generateIds(delayedId)
            clockForRecording()

            handler.handle(listOf(call("c1", delay = 45)), ownerRaw)

            delayedEvents.assertCount(1)
            delayedEvents.assertContains(scheduled(delayedId, callContent("c1"), 45))
            repository.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a delayed phone message keeps its text in the scheduled row and stores nothing visible`() =
        runTest {
            val delayedId = UUID.randomUUID()
            idGenerator.generateIds(delayedId)
            clockForRecording()

            handler.handle(listOf(text("m1", delay = 10, text = "secret")), ownerRaw)

            delayedEvents.assertContains(scheduled(delayedId, textContent("m1", "secret"), 10))
            phones.assertContains(PhoneMother.open(investigationId))
            repository.assertEmpty()
        }

    @Test
    fun `immediate and delayed events of one list are split and the delayed ones keep their batch index`() =
        runTest {
            val first = UUID.randomUUID()
            val second = UUID.randomUUID()
            idGenerator.generateIds(first, second)
            clockForRecording(1)

            handler.handle(listOf(text("late", delay = 10), text("now"), text("later", delay = 20)), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(recorded(textAnnouncement("now", 1), 1))
            phones.assertContains(phoneWith(storedText("now", 1)))
            delayedEvents.assertCount(2)
            delayedEvents.assertContains(scheduled(first, textContent("late"), 10, batchIndex = 0))
            delayedEvents.assertContains(scheduled(second, textContent("later"), 20, batchIndex = 1))
        }

    @Test
    fun `delayed events sharing a delay are scheduled one millisecond apart in the given order whatever their ids`() =
        runTest {
            val first = UUID.fromString("ffffffff-0000-0000-0000-000000000001")
            val second = UUID.fromString("00000000-0000-0000-0000-000000000002")
            val third = UUID.fromString("88888888-0000-0000-0000-000000000003")
            idGenerator.generateIds(first, second, third)
            clockForRecording()

            handler.handle(listOf(text("a", delay = 30), text("b", delay = 30), call("c", delay = 30)), ownerRaw)

            delayedEvents.assertCount(3)
            delayedEvents.assertContains(scheduled(first, textContent("a"), 30, batchIndex = 0))
            delayedEvents.assertContains(scheduled(second, textContent("b"), 30, batchIndex = 1))
            delayedEvents.assertContains(scheduled(third, callContent("c"), 30, batchIndex = 2))
        }

    @Test
    fun `several immediate phone events are recorded and stored in the given order`() =
        runTest {
            clockForRecording(3)

            handler.handle(listOf(text("a"), call("b"), text("c")), ownerRaw)

            repository.assertCount(3)
            repository.assertContains(recorded(textAnnouncement("a", 1), 1))
            repository.assertContains(recorded(callAnnouncement("b", 2), 2))
            repository.assertContains(recorded(textAnnouncement("c", 3), 3))
            phones.assertContains(phoneWith(storedText("a", 1), storedCall("b", 2), storedText("c", 3)))
            allocator.assertLastAllocated(investigationId, SequenceNumber.createOrElse(3) { error("bad sequence") })
        }

    @Test
    fun `text image and voice note messages from known and unknown senders are stored with their full content`() =
        runTest {
            clockForRecording(3)

            handler.handle(
                listOf(
                    RecordPhoneMessageReceived(rawInvestigationId, "text", 0, adaSender, PhoneContentToRecord.Text("hello")),
                    RecordPhoneMessageReceived(rawInvestigationId, "image", 0, PhoneSenderToRecord.Unknown("Blocked number"), PhoneContentToRecord.Image("media/picture.png")),
                    RecordPhoneMessageReceived(rawInvestigationId, "voice", 0, adaSender, PhoneContentToRecord.VoiceNote("media/voice.mp3")),
                ),
                ownerRaw,
            )

            phones.assertContains(
                phoneWith(
                    storedText("text", 1, "hello"),
                    storedEntry(
                        "image",
                        2,
                        PhoneEntryContentMother.message(
                            StoredPhoneSenderMother.unknown(StoredSenderLabelMother.of("Blocked number")),
                            StoredMessageContentMother.image(StoredMediaKeyMother.of("media/picture.png")),
                        ),
                    ),
                    storedEntry(
                        "voice",
                        3,
                        PhoneEntryContentMother.message(adaStoredSender, StoredMessageContentMother.voiceNote(StoredMediaKeyMother.of("media/voice.mp3"))),
                    ),
                ),
            )
            repository.assertCount(3)
            repository.assertContains(recorded(textAnnouncement("image", 2), 2))
            repository.assertContains(recorded(textAnnouncement("voice", 3), 3))
        }

    @Test
    fun `a call from a known and from an unknown caller is stored with its recording`() =
        runTest {
            clockForRecording(2)

            handler.handle(listOf(call("known"), call("unknown", caller = PhoneSenderToRecord.Unknown("Private number"))), ownerRaw)

            phones.assertContains(
                phoneWith(
                    storedCall("known", 1),
                    storedEntry(
                        "unknown",
                        2,
                        PhoneEntryContentMother.call(
                            StoredPhoneSenderMother.unknown(StoredSenderLabelMother.of("Private number")),
                            StoredMediaKeyMother.of("recordings/unknown.mp3"),
                        ),
                    ),
                ),
            )
            repository.assertCount(2)
            repository.assertContains(recorded(callAnnouncement("known", 1), 1))
            repository.assertContains(recorded(callAnnouncement("unknown", 2), 2))
        }

    @Test
    fun `the same phone event twice in one batch is stored and announced once`() =
        runTest {
            clockForRecording(2)

            handler.handle(listOf(text("a"), text("a", text = "again")), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(recorded(textAnnouncement("a", 1), 1))
            phones.assertContains(phoneWith(storedText("a", 1)))
            allocator.assertLastAllocated(investigationId, SequenceNumber.first())
        }

    @Test
    fun `a phone event already stored in the phone is not announced again and takes no sequence`() =
        runTest {
            phones.elements[investigationId] = phoneWith(storedText("a", 1))
            clockForRecording(1)

            handler.handle(listOf(text("a")), ownerRaw)

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            phones.assertContains(phoneWith(storedText("a", 1)))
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
                clockForRecording(1)
                assertFailsWith<IllegalStateException>("Expected a failure for $command") { handler.handle(listOf(command), ownerRaw) }
            }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
        }

    @Test
    fun `an unknown investigation is rejected for an immediate phone message`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(text("a", investigation = InvestigationIdMother.random().value.toString())), ownerRaw)
            }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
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
            phones.assertContains(PhoneMother.open(investigationId))
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(listOf(text("a", investigation = "not-a-uuid")), ownerRaw) }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(listOf(text("a")), "not-a-uuid") }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a failure scheduling a delayed event propagates`() =
        runTest {
            idGenerator.willReturnRandomIds()
            clockForRecording()
            delayedEvents.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a", delay = 5)), ownerRaw) }

            delayedEvents.assertEmpty()
        }

    @Test
    fun `a failure recording the announcement of an immediate phone event propagates`() =
        runTest {
            clockForRecording(1)
            val failure = IllegalStateException("database down")
            repository.shouldFailOnSaveWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a")), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `a failure storing the phone entry propagates and no event is recorded`() =
        runTest {
            clockForRecording(1)
            val failure = IllegalStateException("database down")
            phones.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a")), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an investigation repository failure propagates and nothing is stored`() =
        runTest {
            investigations.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(listOf(text("a"), text("b", delay = 5)), ownerRaw) }

            repository.assertEmpty()
            delayedEvents.assertEmpty()
            phones.assertContains(PhoneMother.open(investigationId))
        }
}
