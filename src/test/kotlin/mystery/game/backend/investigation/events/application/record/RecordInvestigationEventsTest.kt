package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.events.domain.exception.InvalidHintId
import mystery.game.backend.investigation.events.domain.exception.InvalidHintNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.AttemptsLeftMother
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.mother.DetectiveNameMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.MemberIdMother
import mystery.game.backend.investigation.events.mother.NoteIdMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

private typealias CommandFactory = (String) -> RecordInvestigationEventCommand

class RecordInvestigationEventsTest {
    private val repository = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val idGenerator = FakeIdGenerator()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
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
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")
    private val stage = StageIdMother.of("stage-a")
    private val otherStage = StageIdMother.of("stage-b")
    private val hint = HintIdMother.random()
    private val hintNumber = HintNumberMother.random()
    private val note = NoteIdMother.random()
    private val member = MemberIdMother.random()

    private val commandFactories: Map<KClass<out RecordInvestigationEventCommand>, CommandFactory> =
        mapOf(
            RecordStageUnlocked::class to { id -> RecordStageUnlocked(id, stage.value) },
            RecordStageSolutionRevealed::class to { id -> RecordStageSolutionRevealed(id, stage.value, isLastStage = false) },
            RecordHintRevealed::class to { id -> RecordHintRevealed(id, stage.value, hint.value.toString(), hintNumber.value) },
            RecordInvestigationEnded::class to { id -> RecordInvestigationEnded(id) },
            RecordInvestigationCanceled::class to { id -> RecordInvestigationCanceled(id) },
            RecordIntroStarted::class to { id -> RecordIntroStarted(id) },
            RecordAccusationStarted::class to { id -> RecordAccusationStarted(id) },
            RecordAccusationSucceeded::class to { id -> RecordAccusationSucceeded(id, "ada") },
            RecordAccusationFailed::class to { id -> RecordAccusationFailed(id, "ada", 2) },
            RecordAccusationAttemptsExhausted::class to { id -> RecordAccusationAttemptsExhausted(id, "ada") },
            RecordNoteAddedToBoard::class to { id -> RecordNoteAddedToBoard(id, note.value.toString()) },
            RecordNoteEditedOnBoard::class to { id -> RecordNoteEditedOnBoard(id, note.value.toString()) },
            RecordNoteRemovedFromBoard::class to { id -> RecordNoteRemovedFromBoard(id, note.value.toString()) },
            RecordMemberJoined::class to { id -> RecordMemberJoined(id, member.value.toString(), MemberRoleToRecord.Lead) },
            RecordMemberRemoved::class to { id -> RecordMemberRemoved(id, member.value.toString()) },
            RecordPhoneMessageReceived::class to { id ->
                RecordPhoneMessageReceived(id, "phone-message", 0, PhoneSenderToRecord.Unknown("caller"), PhoneContentToRecord.Text("hello"))
            },
            RecordPhoneCallReceived::class to { id ->
                RecordPhoneCallReceived(id, "phone-call", 0, PhoneSenderToRecord.Unknown("caller"), "recordings/call.mp3")
            },
        )

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        delayedEvents.resetFake()
        idGenerator.resetFake()
        investigations.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        phones.resetFake()
        phones.elements[investigationId] = PhoneMother.open(investigationId)
        ownInvestigation(investigationId)
    }

    private fun ownInvestigation(id: InvestigationId) {
        investigations.elements[id] = InvestigationMother.ongoing(id = id, userId = owner)
    }

    private fun unlocked(
        id: InvestigationId = investigationId,
        rawStage: String = stage.value,
    ) = RecordStageUnlocked(id.value.toString(), rawStage)

    private fun event(
        payload: InvestigationEventPayload,
        sequence: Long,
        id: InvestigationId = investigationId,
    ): InvestigationEvent =
        InvestigationEventMother.of(payload, id, SequenceNumberMother.of(sequence), createdAt = now)

    @Test
    fun `one stage unlocked command saves one event with the first sequence and the clock date`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 1))
        }

    @Test
    fun `a single command runs inside one transaction`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            transactions.assertRanTimes(1)
        }

    @Test
    fun `a batch runs inside exactly one transaction`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked(), unlocked(), unlocked()), ownerRaw)

            transactions.assertRanTimes(1)
        }

    @Test
    fun `the solution revealed on an intermediate stage is recorded for everyone`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(RecordStageSolutionRevealed(investigationId.value.toString(), stage.value, isLastStage = false)),
                ownerRaw,
            )

            val expected = event(InvestigationEventPayloadMother.stageSolutionRevealed(stage, StagePosition.Intermediate), 1)
            repository.assertCount(1)
            repository.assertContains(expected)
            assertEquals(Audience.Everyone, expected.audience())
        }

    @Test
    fun `the solution revealed on the last stage is recorded for the display and the lead`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(RecordStageSolutionRevealed(investigationId.value.toString(), stage.value, isLastStage = true)),
                ownerRaw,
            )

            val expected = event(InvestigationEventPayloadMother.stageSolutionRevealed(stage, StagePosition.Last), 1)
            repository.assertCount(1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `one hint revealed command saves the matching payload`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordHintRevealed(investigationId.value.toString(), stage.value, hint.value.toString(), hintNumber.value)), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.hintRevealed(stage, hint, hintNumber), 1))
        }

    @Test
    fun `one investigation canceled command saves the canceled payload`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordInvestigationCanceled(investigationId.value.toString())), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.investigationCanceled(), 1))
        }

    @Test
    fun `one investigation ended command saves the ended payload`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordInvestigationEnded(investigationId.value.toString())), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.investigationEnded(), 1))
        }

    @Test
    fun `one note added command saves the note added payload with its note for the display only`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordNoteAddedToBoard(investigationId.value.toString(), note.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.noteAddedToBoard(note), 1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `one note edited command saves the note edited payload with its note for the display only`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordNoteEditedOnBoard(investigationId.value.toString(), note.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.noteEditedOnBoard(note), 1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `one note removed command saves the note removed payload with its note for the display only`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordNoteRemovedFromBoard(investigationId.value.toString(), note.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.noteRemovedFromBoard(note), 1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `member joined commands save the joined payload with each role for the display and lead`() =
        runTest {
            val name = DetectiveNameMother.of("Sherlock")
            clock.willReturn(now)

            handler.handle(
                listOf(
                    RecordMemberJoined(investigationId.value.toString(), member.value.toString(), MemberRoleToRecord.Lead),
                    RecordMemberJoined(investigationId.value.toString(), member.value.toString(), MemberRoleToRecord.Display),
                    RecordMemberJoined(investigationId.value.toString(), member.value.toString(), MemberRoleToRecord.Detective("Sherlock")),
                ),
                ownerRaw,
            )

            repository.assertCount(3)
            val lead = event(InvestigationEventPayloadMother.memberJoined(member, JoinedRoleMother.lead()), 1)
            repository.assertContains(lead)
            repository.assertContains(event(InvestigationEventPayloadMother.memberJoined(member, JoinedRoleMother.display()), 2))
            repository.assertContains(event(InvestigationEventPayloadMother.memberJoined(member, JoinedRoleMother.detective(name)), 3))
            assertEquals(Audience.DisplayAndLead, lead.audience())
        }

    @Test
    fun `a member removed command saves the removed payload for the display and lead`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordMemberRemoved(investigationId.value.toString(), member.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.memberRemoved(member), 1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `an accusation started command saves the notice for the display only`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordAccusationStarted(investigationId.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.accusationStarted(), 1)
            repository.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `an intro started command saves the notice for everyone`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordIntroStarted(investigationId.value.toString())), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.introStarted(), 1)
            repository.assertContains(expected)
            assertEquals(Audience.Everyone, expected.audience())
            assertFalse(expected.isTerminal())
        }

    @Test
    fun `an accusation failed command saves the character and attempts left for everyone`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordAccusationFailed(investigationId.value.toString(), "ada", 1)), ownerRaw)

            repository.assertCount(1)
            val expected =
                event(InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada"), AttemptsLeftMother.of(1)), 1)
            repository.assertContains(expected)
            assertEquals(Audience.Everyone, expected.audience())
        }

    @Test
    fun `an accusation failed command with no attempts left is accepted`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordAccusationFailed(investigationId.value.toString(), "ada", 0)), ownerRaw)

            repository.assertContains(
                event(InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada"), AttemptsLeftMother.of(0)), 1),
            )
        }

    @Test
    fun `an accusation failed command with negative attempts left is a corrupt command and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(listOf(RecordAccusationFailed(investigationId.value.toString(), "ada", -1)), ownerRaw)
            }

            repository.assertEmpty()
        }

    @Test
    fun `an accusation attempts exhausted command saves the notice for everyone with the accused character`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordAccusationAttemptsExhausted(investigationId.value.toString(), "ada")), ownerRaw)

            repository.assertCount(1)
            val expected = event(InvestigationEventPayloadMother.accusationAttemptsExhausted(CharacterIdMother.of("ada")), 1)
            repository.assertContains(expected)
            assertEquals(Audience.Everyone, expected.audience())
        }

    @Test
    fun `a blank detective name is a corrupt command and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(
                    listOf(RecordMemberJoined(investigationId.value.toString(), member.value.toString(), MemberRoleToRecord.Detective(" "))),
                    ownerRaw,
                )
            }

            repository.assertEmpty()
        }

    @Test
    fun `a malformed member id is a corrupt command and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(listOf(RecordMemberRemoved(investigationId.value.toString(), "not-a-uuid")), ownerRaw)
            }

            repository.assertEmpty()
        }

    @Test
    fun `two commands for one investigation get consecutive sequences in order and the same date`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(
                    unlocked(),
                    RecordStageSolutionRevealed(investigationId.value.toString(), otherStage.value, isLastStage = false),
                ),
                ownerRaw,
            )

            repository.assertCount(2)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 1))
            repository.assertContains(
                event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage, StagePosition.Intermediate), 2),
            )
            allocator.assertLastAllocated(investigationId, SequenceNumberMother.of(2))
        }

    @Test
    fun `two investigations have independent sequences`() =
        runTest {
            val other = InvestigationIdMother.random()
            ownInvestigation(other)
            clock.willReturn(now)

            handler.handle(listOf(unlocked(investigationId), unlocked(other), unlocked(investigationId)), ownerRaw)

            repository.assertCount(3)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 1, other))
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 2))
            allocator.assertLastAllocated(investigationId, SequenceNumberMother.of(2))
            allocator.assertLastAllocated(other, SequenceNumberMother.of(1))
        }

    @Test
    fun `recording continues after an already allocated sequence`() =
        runTest {
            allocator.startAfter(investigationId, SequenceNumberMother.of(41))
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 42))
        }

    @Test
    fun `every command type is covered and recorded`() =
        runTest {
            assertEquals(RecordInvestigationEventCommand::class.sealedSubclasses.toSet(), commandFactories.keys)
            commandFactories.values.forEach { factory ->
                repository.resetFake()
                allocator.resetFake()
                phones.resetFake()
                phones.elements[investigationId] = PhoneMother.open(investigationId)
                clock.resetFake()
                clock.willReturn(now, now)

                handler.handle(listOf(factory(investigationId.value.toString())), ownerRaw)

                repository.assertCount(1)
                repository.assertContainsId(investigationId to SequenceNumberMother.of(1))
            }
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidInvestigationId> {
                handler.handle(listOf(unlocked(), RecordStageUnlocked("not-a-uuid", stage.value)), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid stage is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidStageId> { handler.handle(listOf(unlocked(), unlocked(rawStage = " ")), ownerRaw) }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a hint number below one is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            listOf(0, -1).forEach { raw ->
                assertFailsWith<InvalidHintNumber>("raw=$raw") {
                    handler.handle(listOf(unlocked(), RecordHintRevealed(investigationId.value.toString(), stage.value, hint.value.toString(), raw)), ownerRaw)
                }
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid hint is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidHintId> {
                handler.handle(listOf(unlocked(), RecordHintRevealed(investigationId.value.toString(), stage.value, "not-a-uuid", hintNumber.value)), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an empty list is rejected`() =
        runTest {
            assertFailsWith<IllegalArgumentException> { handler.handle(emptyList(), ownerRaw) }

            repository.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an exists failure bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }

    @Test
    fun `a save failure after allocation bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("write failed")
            repository.shouldFailOnSaveWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `a save failure on the second event bubbles up`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("write failed")
            repository.shouldFailOnSaveWith(failure, afterSuccessfulSaves = 1)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked(), unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
        }

    @Test
    fun `an allocator failure bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("counter down")
            allocator.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an event already recorded at the allocated sequence is not overwritten`() =
        runTest {
            val existing = event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage), 42)
            repository.save(existing)
            allocator.startAfter(investigationId, SequenceNumberMother.of(41))
            clock.willReturn(now)

            assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(listOf(unlocked()), ownerRaw) }

            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a collision on the second event keeps the first saved and the existing one untouched`() =
        runTest {
            val existing = event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage), 2)
            repository.save(existing)
            clock.willReturn(now)

            assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(listOf(unlocked(), unlocked()), ownerRaw) }

            repository.assertCount(2)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage), 1))
            repository.assertContains(existing)
        }

    @Test
    fun `another user cannot record and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked()), UserIdMother.random().value.toString())
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an unknown investigation is not found and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked(InvestigationIdMother.random())), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a batch with one owned and one foreign investigation records nothing`() =
        runTest {
            val foreign = InvestigationIdMother.random()
            investigations.elements[foreign] = InvestigationMother.ongoing(id = foreign)
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked(investigationId), unlocked(foreign)), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidUserId> { handler.handle(listOf(unlocked()), "not-a-uuid") }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }
}
